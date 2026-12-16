package com.mylvy.reflectoflow.BusinessLayer;

import com.mylvy.reflectoflow.DataLayer.Subcontractor.Subcontractor;
import com.mylvy.reflectoflow.DataLayer.Subcontractor.SubcontractorRepository;
import com.mylvy.reflectoflow.DataLayer.quote.QuoteEntity;
import com.mylvy.reflectoflow.DataLayer.quote.QuoteRepository;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.*;
import com.mylvy.reflectoflow.DataLayer.subcontractorNotification.SubcontractorNotificationRepository;
import com.mylvy.reflectoflow.Exceptions.Exceptions.ResourceNotFoundException;
import com.mylvy.reflectoflow.Exceptions.Exceptions.SubcontractorAccountLinkDeniedException;
import com.mylvy.reflectoflow.MappingLayer.SubcontractorWork.SubcontractorWorkResponseMapper;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.CompletedSiteEvaluationResponseModel;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.QuoteDetailsResponseDTO;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.WindowMeasurementResponseDTO;
import com.mylvy.reflectoflow.PresentationLayer.SubcontractorWork.AssignedWorkResponseModel;
import com.mylvy.reflectoflow.PresentationLayer.SubcontractorWork.NotificationResponseModel;
import com.mylvy.reflectoflow.configuration.BusinessDay;
import java.time.Clock;
import java.util.List;

import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Service
public class SubcontractorWorkServiceImpl implements SubcontractorWorkService {

    private final SubcontractorRepository subcontractors;
    private final SiteEvaluationRepository siteEvaluations;
    private final SubcontractorNotificationRepository notifications;
    private final SubcontractorWorkResponseMapper responseMapper;
    private final BusinessDay businessDay;
    private final Clock clock;
    private final QuoteRepository quotes;
    private final WindowMeasurementRepository windowMeasurements;
    public SubcontractorWorkServiceImpl(SubcontractorRepository subcontractors,
                                        SiteEvaluationRepository siteEvaluations,
                                        SubcontractorNotificationRepository notifications,
                                        SubcontractorWorkResponseMapper responseMapper,
                                        BusinessDay businessDay,
                                        Clock clock, QuoteRepository quotes, WindowMeasurementRepository windowMeasurements) {
        this.subcontractors = subcontractors;
        this.siteEvaluations = siteEvaluations;
        this.notifications = notifications;
        this.responseMapper = responseMapper;
        this.businessDay = businessDay;
        this.clock = clock;
        this.quotes = quotes;
        this.windowMeasurements = windowMeasurements;
    }

    @Override
    public Flux<AssignedWorkResponseModel> getAssignedWork(String clerkUserId) {
        return currentSubcontractor(clerkUserId)
                .flatMapMany(subcontractor -> siteEvaluations.findScheduledForSubcontractorSince(
                        SiteEvaluationStatus.IN_PROGRESS.name(), subcontractor.id(), businessDay.startOfToday()))
                .map(responseMapper::toAssignedWork);
    }

    @Override
    public Mono<AssignedWorkResponseModel> getAssignedSiteEvaluation(String clerkUserId, int siteEvaluationId) {
        return currentSubcontractor(clerkUserId)
                .flatMap(subcontractor -> siteEvaluations.findAssignedById(siteEvaluationId, subcontractor.id()))
                .switchIfEmpty(Mono.error(new ResourceNotFoundException("Assigned site evaluation not found: " + siteEvaluationId)))
                .map(responseMapper::toAssignedWork);
    }

    @Override
    public Flux<NotificationResponseModel> getNotifications(String clerkUserId) {
        return currentSubcontractor(clerkUserId)
                .flatMapMany(subcontractor -> notifications.findUnreadForSubcontractor(subcontractor.id()))
                .map(responseMapper::toNotification);
    }

    @Override
    public Mono<Void> dismissNotification(String clerkUserId, int notificationId) {
        return currentSubcontractor(clerkUserId)
                .flatMap(subcontractor -> notifications.markRead(notificationId, subcontractor.id(), clock.instant()))
                .flatMap(updated -> updated == 0
                        ? Mono.error(new ResourceNotFoundException("Notification not found: " + notificationId))
                        : Mono.empty());
    }

    @Override
    public Flux<AssignedWorkResponseModel> getCompletedWork(String clerkUserId) {
        return currentSubcontractor(clerkUserId)
                .flatMapMany(subcontractor ->
                        siteEvaluations.findCompletedForSubcontractor(subcontractor.id()))
                .flatMap(this::toCompletedAssignedWork);
    }

    private Mono<AssignedWorkResponseModel> toCompletedAssignedWork(
            ScheduledSiteEvaluation scheduledEvaluation) {

        int evaluationId = scheduledEvaluation.id();

        return siteEvaluations.findById(evaluationId)
                .zipWith(windowMeasurements.findAllBySiteEvaluationIdOrderById(evaluationId)
                        .collectList())
                .flatMap(tuple -> {
                    SiteEvaluation evaluation = tuple.getT1();
                    List<WindowMeasurement> measurements = tuple.getT2();

                    return quotes.findBySiteEvaluationId(evaluationId)
                            .map(this::toQuoteOutcome)
                            .defaultIfEmpty(new QuoteOutcomeResponseDTO(
                                    QuoteOutcomeStatus.UNKNOWN,
                                    null
                            ))
                            .map(quoteOutcome -> {
                                CompletedSiteEvaluationResponseModel completedRecord =
                                        new CompletedSiteEvaluationResponseModel(
                                                evaluation.completedAt(),
                                                evaluation.installationDifficulty(),
                                                evaluation.expectedWorkHours(),
                                                evaluation.siteNotes(),
                                                measurements.stream()
                                                        .map(this::toWindowMeasurementResponse)
                                                        .toList(),
                                                quoteOutcome
                                        );

                                return responseMapper.toAssignedWork(
                                        scheduledEvaluation,
                                        completedRecord
                                );
                            });
                });
    }

    private QuoteOutcomeResponseDTO toQuoteOutcome(QuoteEntity quote) {
        if (!"DRAFT".equals(quote.getStatus())) {
            return new QuoteOutcomeResponseDTO(
                    QuoteOutcomeStatus.UNKNOWN,
                    null
            );
        }

        QuoteDetailsResponseDTO details = new QuoteDetailsResponseDTO(
                quote.getId(),
                quote.getMaterialAmount(),
                quote.getLabourAmount(),
                quote.getSubtotal(),
                quote.getGstAmount(),
                quote.getQstAmount(),
                quote.getTotalAmount(),
                quote.getStatus(),
                quote.getGstRate(),
                quote.getQstRate(),
                quote.getLabourHours(),
                quote.getHourlyRate()
        );

        return new QuoteOutcomeResponseDTO(
                QuoteOutcomeStatus.DRAFT_READY,
                details
        );
    }

    private WindowMeasurementResponseDTO toWindowMeasurementResponse(
            WindowMeasurement measurement) {

        return new WindowMeasurementResponseDTO(
                measurement.getId(),
                measurement.getLocation(),
                measurement.getWidth(),
                measurement.getHeight(),
                measurement.getQuantity(),
                measurement.getSurfaceType(),
                measurement.getRecommendedFilm(),
                measurement.getMaterialAmount(),
                measurement.getMaterialUnit()
        );
    }
    private Mono<Subcontractor> currentSubcontractor(String clerkUserId) {
        return subcontractors.findByClerkUserId(clerkUserId)
                .filter(Subcontractor::active)
                .switchIfEmpty(Mono.error(new SubcontractorAccountLinkDeniedException()));
    }
}
