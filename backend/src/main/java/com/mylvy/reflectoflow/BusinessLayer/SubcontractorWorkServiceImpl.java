
package com.mylvy.reflectoflow.BusinessLayer;

import com.mylvy.reflectoflow.DataLayer.siteEvaluation.SiteEvaluation;
import com.mylvy.reflectoflow.DataLayer.subcontractorNotification.SubcontractorNotificationRepository;
import com.mylvy.reflectoflow.Exceptions.Exceptions.ResourceNotFoundException;
import com.mylvy.reflectoflow.MappingLayer.SubcontractorWork.SubcontractorWorkResponseMapper;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.QuoteDetailsResponseDTO;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.QuoteOutcomeResponseDTO;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.QuoteOutcomeStatus;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.QuoteSummaryResponseDTO;
import com.mylvy.reflectoflow.PresentationLayer.SubcontractorWork.AssignedWorkResponseModel;
import com.mylvy.reflectoflow.PresentationLayer.SubcontractorWork.NotificationResponseModel;
import com.mylvy.reflectoflow.configuration.BusinessDay;

import java.time.Clock;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Service
public class SubcontractorWorkServiceImpl implements SubcontractorWorkService {

    private static final Logger log =
            LoggerFactory.getLogger(SubcontractorWorkServiceImpl.class);

    private static final QuoteOutcomeResponseDTO UNKNOWN_QUOTE_OUTCOME =
            new QuoteOutcomeResponseDTO(QuoteOutcomeStatus.UNKNOWN, null);

    private final SubcontractorService subcontractorService;
    private final SiteEvaluationService siteEvaluationService;
    private final SubcontractorNotificationRepository notifications;
    private final SubcontractorWorkResponseMapper responseMapper;
    private final BusinessDay businessDay;
    private final Clock clock;
    private final Optional<QuoteOutcomeLookup> quoteOutcomeLookup;

    public SubcontractorWorkServiceImpl(
            SubcontractorService subcontractorService,
            SiteEvaluationService siteEvaluationService,
            SubcontractorNotificationRepository notifications,
            SubcontractorWorkResponseMapper responseMapper,
            BusinessDay businessDay,
            Clock clock,
            Optional<QuoteOutcomeLookup> quoteOutcomeLookup) {

        this.subcontractorService = subcontractorService;
        this.siteEvaluationService = siteEvaluationService;
        this.notifications = notifications;
        this.responseMapper = responseMapper;
        this.businessDay = businessDay;
        this.clock = clock;
        this.quoteOutcomeLookup = quoteOutcomeLookup;
    }

    @Override
    public Flux<AssignedWorkResponseModel> getAssignedWork(String clerkUserId) {
        return subcontractorService.getActiveLinkedSubcontractor(clerkUserId)
                .flatMapMany(subcontractor ->
                        siteEvaluationService.getUpcomingEvaluations(
                                subcontractor.id(), businessDay.startOfToday()))
                .map(assigned -> responseMapper.toAssignedWork(assigned, null));
    }

    @Override
    public Mono<AssignedWorkResponseModel> getAssignedSiteEvaluation(
            String clerkUserId, int siteEvaluationId) {

        return subcontractorService.getActiveLinkedSubcontractor(clerkUserId)
                .flatMap(subcontractor ->
                        siteEvaluationService.getAssignedEvaluation(
                                siteEvaluationId, subcontractor.id()))
                .switchIfEmpty(Mono.error(
                        new ResourceNotFoundException(
                                "Assigned site evaluation not found: " + siteEvaluationId)))
                .flatMap(assigned -> {
                    SiteEvaluation evaluation = assigned.evaluation();

                    if (evaluation.status() !=
                            com.mylvy.reflectoflow.DataLayer.siteEvaluation.SiteEvaluationStatus.COMPLETED) {
                        return Mono.just(responseMapper.toAssignedWork(assigned, null));
                    }

                    return siteEvaluationService
                            .getWindowMeasurements(evaluation.id())
                            .collectList()
                            .zipWith(findQuoteOutcome(evaluation.id()),
                                    (measurements, quoteOutcome) ->
                                            responseMapper.toAssignedWork(
                                                    assigned,
                                                    responseMapper.toCompletedRecord(
                                                            evaluation,
                                                            measurements,
                                                            quoteOutcome)));
                });
    }

    @Override
    public Flux<NotificationResponseModel> getNotifications(String clerkUserId) {
        return subcontractorService.getActiveLinkedSubcontractor(clerkUserId)
                .flatMapMany(subcontractor ->
                        notifications.findUnreadForSubcontractor(subcontractor.id()))
                .map(responseMapper::toNotification);
    }

    @Override
    public Mono<Void> dismissNotification(String clerkUserId, int notificationId) {
        return subcontractorService.getActiveLinkedSubcontractor(clerkUserId)
                .flatMap(subcontractor ->
                        notifications.markRead(
                                notificationId, subcontractor.id(), clock.instant()))
                .flatMap(updated -> updated == 0
                        ? Mono.error(new ResourceNotFoundException(
                        "Notification not found: " + notificationId))
                        : Mono.empty());
    }

    @Override
    public Flux<AssignedWorkResponseModel> getCompletedWork(String clerkUserId) {
        return subcontractorService.getActiveLinkedSubcontractor(clerkUserId)
                .flatMapMany(subcontractor ->
                        siteEvaluationService.getCompletedEvaluations(subcontractor.id()))
                .flatMap(assigned -> {
                    SiteEvaluation evaluation = assigned.evaluation();

                    return siteEvaluationService
                            .getWindowMeasurements(evaluation.id())
                            .collectList()
                            .zipWith(findQuoteOutcome(evaluation.id()),
                                    (measurements, quoteOutcome) ->
                                            responseMapper.toAssignedWork(
                                                    assigned,
                                                    responseMapper.toCompletedRecord(
                                                            evaluation,
                                                            measurements,
                                                            quoteOutcome)));
                });
    }

    private Mono<QuoteOutcomeResponseDTO> findQuoteOutcome(int siteEvaluationId) {
        return Mono.justOrEmpty(quoteOutcomeLookup)
                .flatMap(lookup -> lookup.findQuoteOutcome(siteEvaluationId))
                .filter(this::isConsistentQuoteOutcome)
                .onErrorResume(error -> {
                    log.warn(
                            "Could not read quote outcome for site evaluation {}",
                            siteEvaluationId,
                            error);
                    return Mono.empty();
                })
                .defaultIfEmpty(UNKNOWN_QUOTE_OUTCOME);
    }

    private boolean isConsistentQuoteOutcome(QuoteOutcomeResponseDTO outcome) {
        QuoteDetailsResponseDTO draftQuote = outcome.draftQuote();
        return switch (outcome.status()) {
            case DRAFT_READY -> draftQuote != null
                    && "DRAFT".equals(draftQuote.getStatus());
            case CALCULATION_FAILED, UNKNOWN -> draftQuote == null;
            case null -> false;
        };
    }
}
