package com.mylvy.reflectoflow.BusinessLayer;

import com.mylvy.reflectoflow.DataLayer.Subcontractor.Subcontractor;
import com.mylvy.reflectoflow.DataLayer.Subcontractor.SubcontractorRepository;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequest;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequestRepository;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequestStatus;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.QuoteFilmType;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.SiteEvaluation;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.SiteEvaluationRepository;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.SiteEvaluationStatus;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.WindowMeasurement;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.WindowMeasurementRepository;
import com.mylvy.reflectoflow.DataLayer.subcontractorNotification.SubcontractorNotification;
import com.mylvy.reflectoflow.DataLayer.subcontractorNotification.SubcontractorNotificationRepository;
import com.mylvy.reflectoflow.Exceptions.Exceptions.QuoteRequestAlreadyHandledException;
import com.mylvy.reflectoflow.Exceptions.Exceptions.RequestValidationException;
import com.mylvy.reflectoflow.Exceptions.Exceptions.ResourceNotFoundException;
import com.mylvy.reflectoflow.Exceptions.Exceptions.SiteEvaluationNotChangeableException;
import com.mylvy.reflectoflow.Exceptions.Exceptions.SubcontractorAccountLinkDeniedException;
import com.mylvy.reflectoflow.Exceptions.Exceptions.SubcontractorNotAssignableException;
import com.mylvy.reflectoflow.Exceptions.Exceptions.SubcontractorUnavailableException;
import com.mylvy.reflectoflow.MappingLayer.SiteEvaluation.SiteEvaluationResponseMapper;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.AssignableSubcontractorResponseModel;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.QuoteSummaryResponseDTO;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.ScheduledSiteEvaluationResponseModel;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.SiteEvaluationRequestModel;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.SiteEvaluationResponseModel;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.SiteEvaluationSubmissionRequest;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.SiteEvaluationSubmissionResponseDTO;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.SubmissionOutcome;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.WindowMeasurementRequestDto;
import com.mylvy.reflectoflow.Validation.SiteEvaluationSubmissionValidator;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.reactive.TransactionalOperator;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Service
public class SiteEvaluationServiceImpl implements SiteEvaluationService {

    private static final String STARTS_AT_FIELD = "startsAt";
    private static final String STARTS_AT_IN_THE_PAST = "siteEvaluation.startsAt.past";
    private static final Logger log = LoggerFactory.getLogger(SiteEvaluationServiceImpl.class);
    private static final String IN_PROGRESS = SiteEvaluationStatus.IN_PROGRESS.name();

    private final QuoteRequestRepository quoteRequests;
    private final SubcontractorRepository subcontractors;
    private final SiteEvaluationRepository siteEvaluations;
    private final WindowMeasurementRepository windows;
    private final SubcontractorNotificationRepository notifications;
    private final SiteEvaluationResponseMapper responseMapper;
    private final SiteEvaluationEmailService emails;
    private final TransactionalOperator transactions;
    private final Clock clock;
    private final Duration evaluationDuration;
    private QuoteService quoteService;

    public SiteEvaluationServiceImpl(QuoteRequestRepository quoteRequests,
                                     SubcontractorRepository subcontractors,
                                     SiteEvaluationRepository siteEvaluations,
                                     WindowMeasurementRepository windows,
                                     SubcontractorNotificationRepository notifications,
                                     SiteEvaluationResponseMapper responseMapper,
                                     TransactionalOperator transactions,
                                     Clock clock,
                                     @Value("${app.site-evaluation.duration-minutes}") long durationMinutes,
                                     SiteEvaluationEmailService emails) {
        this.quoteRequests = quoteRequests;
        this.subcontractors = subcontractors;
        this.siteEvaluations = siteEvaluations;
        this.windows = windows;
        this.notifications = notifications;
        this.responseMapper = responseMapper;
        this.emails = emails;
        this.transactions = transactions;
        this.clock = clock;
        this.evaluationDuration = Duration.ofMinutes(durationMinutes);
    }

    @Autowired(required = false)
    void setQuoteService(QuoteService quoteService) {
        this.quoteService = quoteService;
    }

    @Override
    public Flux<AssignableSubcontractorResponseModel> getAssignableSubcontractors() {
        return subcontractors.findLinkedActiveOrderByFullName()
                .map(responseMapper::toAssignableSubcontractor);
    }

    @Override
    public Mono<SiteEvaluationResponseModel> assignSiteEvaluation(
            String quoteRequestId, SiteEvaluationRequestModel request) {
        Instant startsAt = request.getStartsAt();
        if (!startsAt.isAfter(clock.instant())) {
            return Mono.error(new RequestValidationException(Map.of(STARTS_AT_FIELD, STARTS_AT_IN_THE_PAST)));
        }
        Instant endsAt = startsAt.plus(evaluationDuration);

        Mono<Assignment> assignment = findNewRequest(quoteRequestId)
                .flatMap(quoteRequest -> lockActiveSubcontractor(request.getSubcontractorId())
                        .flatMap(subcontractor -> ensureAvailable(subcontractor, startsAt, endsAt)
                                .then(Mono.defer(() -> siteEvaluations.save(newAssignment(
                                        quoteRequest.getId(), subcontractor.id(), startsAt, endsAt))))
                                .flatMap(saved -> markEvaluationScheduled(quoteRequest)
                                        .map(updated -> new Assignment(updated, subcontractor, saved, true)))));

        return transactions.transactional(assignment)
                .onErrorMap(DuplicateKeyException.class, QuoteRequestAlreadyHandledException::new)
                .flatMap(this::emailNewAssignee);
    }

    private SiteEvaluation newAssignment(int quoteRequestId, int subcontractorId, Instant startsAt, Instant endsAt) {
        return new SiteEvaluation(null, quoteRequestId, subcontractorId, startsAt, endsAt, clock.instant(),
                SiteEvaluationStatus.IN_PROGRESS, null, null, null, null);
    }

    @Override
    public Mono<SiteEvaluationSubmissionResponseDTO> submitSiteEvaluation(
            int id, String clerkSubject, SiteEvaluationSubmissionRequest request) {
        return subcontractors.findByClerkUserId(clerkSubject)
                .filter(Subcontractor::active)
                .switchIfEmpty(Mono.error(new SubcontractorAccountLinkDeniedException()))
                .flatMap(actor -> submitAssignedEvaluation(id, actor.id(), request));
    }

    private Mono<SiteEvaluationSubmissionResponseDTO> submitAssignedEvaluation(
            int id, int subcontractorId, SiteEvaluationSubmissionRequest request) {
        Map<String, String> errors = SiteEvaluationSubmissionValidator.validateRequest(request);
        Mono<SiteEvaluation> assigned = findAssignedInProgress(id, subcontractorId);
        if (!errors.isEmpty()) {
            return transactions.transactional(assigned.then())
                    .then(Mono.error(new RequestValidationException(errors)));
        }

        return Mono.defer(() -> {
            Instant completedAt = clock.instant().truncatedTo(ChronoUnit.MICROS);
            Mono<Void> save = assigned.flatMap(evaluation -> {
                List<WindowMeasurement> measurements = request.windowMeasurements().stream()
                        .map(input -> buildMeasurement(id, input)).toList();
                SiteEvaluation completed = complete(evaluation, request, completedAt);
                return saveCompleted(completed, measurements);
            });
            return transactions.transactional(save).then(Mono.defer(() -> calculateQuote(id, completedAt)));
        });
    }

    private SiteEvaluation complete(SiteEvaluation evaluation, SiteEvaluationSubmissionRequest request,
                                    Instant completedAt) {
        return new SiteEvaluation(evaluation.id(), evaluation.quoteRequestId(), evaluation.subcontractorId(),
                evaluation.startsAt(), evaluation.endsAt(), evaluation.assignedAt(), SiteEvaluationStatus.COMPLETED,
                completedAt, cleanText(request.installationDifficulty()), request.expectedWorkHours(),
                cleanText(request.siteNotes()));
    }

    private Mono<SiteEvaluation> findAssignedInProgress(int id, int subcontractorId) {
        return siteEvaluations.findForUpdateById(id)
                .filter(evaluation -> evaluation.subcontractorId() == subcontractorId
                        && evaluation.status() == SiteEvaluationStatus.IN_PROGRESS)
                .switchIfEmpty(Mono.error(new ResourceNotFoundException("Assigned in-progress site evaluation not found")));
    }

    private Mono<Void> saveCompleted(SiteEvaluation completed, List<WindowMeasurement> measurements) {
        return siteEvaluations.save(completed)
                .flatMap(saved -> windows.deleteBySiteEvaluationId(saved.id()))
                .thenMany(windows.saveAll(measurements))
                .then();
    }

    private Mono<SiteEvaluationSubmissionResponseDTO> calculateQuote(int id, Instant completedAt) {
        SiteEvaluationSubmissionResponseDTO failed = new SiteEvaluationSubmissionResponseDTO(
                SubmissionOutcome.SAVED_QUOTE_FAILED, completedAt, null);
        return Mono.defer(() -> {
                    if (quoteService == null) {
                        log.warn("UC-14 is unavailable for completed site evaluation {}", id);
                        return Mono.empty();
                    }
                    return quoteService.calculateQuote(id);
                })
                .map(quote -> new SiteEvaluationSubmissionResponseDTO(SubmissionOutcome.SAVED_QUOTE_READY,
                        completedAt, new QuoteSummaryResponseDTO(quote.quoteId(), quote.totalAmount(), quote.status())))
                .defaultIfEmpty(failed)
                .onErrorResume(error -> {
                    log.warn("UC-14 failed for completed site evaluation {}", id, error);
                    return Mono.just(failed);
                });
    }

    private static WindowMeasurement buildMeasurement(int siteEvaluationId, WindowMeasurementRequestDto input) {
        return new WindowMeasurement(null, siteEvaluationId, cleanText(input.location()), input.width(), input.height(),
                input.quantity().intValueExact(), cleanText(input.surfaceType()), QuoteFilmType.valueOf(input.recommendedFilm()),
                input.materialAmount(), input.materialAmount() == null ? null : input.materialUnit());
    }

    private static String cleanText(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    @Override
    public Flux<ScheduledSiteEvaluationResponseModel> getScheduledSiteEvaluations() {
        return siteEvaluations.findScheduledByStatus(IN_PROGRESS)
                .map(responseMapper::toScheduled);
    }

    @Override
    public Mono<ScheduledSiteEvaluationResponseModel> getScheduledSiteEvaluation(int siteEvaluationId) {
        return siteEvaluations.findScheduledByStatusAndId(IN_PROGRESS, siteEvaluationId)
                .switchIfEmpty(Mono.error(new ResourceNotFoundException("Scheduled site evaluation not found: " + siteEvaluationId)))
                .map(responseMapper::toScheduled);
    }

    @Override
    public Mono<SiteEvaluationResponseModel> changeSiteEvaluation(int siteEvaluationId, SiteEvaluationRequestModel request) {
        Instant startsAt = request.getStartsAt();

        Mono<Assignment> change = siteEvaluations.findForUpdateById(siteEvaluationId)
                .switchIfEmpty(Mono.error(new ResourceNotFoundException("Site evaluation not found: " + siteEvaluationId)))
                .flatMap(current -> ensureChangeable(current, startsAt)
                        .then(quoteRequests.findById(current.quoteRequestId()))
                        .flatMap(quoteRequest -> lockActiveSubcontractor(request.getSubcontractorId())
                                .flatMap(subcontractor -> applyChange(current, quoteRequest, subcontractor, startsAt))));

        return transactions.transactional(change).flatMap(this::emailNewAssignee);
    }

    private Mono<SiteEvaluationResponseModel> emailNewAssignee(Assignment assignment) {
        Mono<Void> email = assignment.newAssignee()
                ? emails.sendAssignment(assignment.subcontractor(), assignment.quoteRequest(), assignment.siteEvaluation().id(),
                        assignment.siteEvaluation().startsAt())
                : Mono.empty();
        return email.thenReturn(responseMapper.toResponse(
                assignment.quoteRequest(), assignment.subcontractor(), assignment.siteEvaluation()));
    }

    private Mono<Assignment> applyChange(SiteEvaluation current, QuoteRequest quoteRequest,
                                                          Subcontractor subcontractor, Instant startsAt) {
        Instant endsAt = startsAt.equals(current.startsAt()) ? current.endsAt() : startsAt.plus(evaluationDuration);
        return ensureAvailableExcept(subcontractor, startsAt, endsAt, current.id())
                .then(Mono.defer(() -> siteEvaluations.save(current.withAssignment(subcontractor.id(), startsAt, endsAt))))
                .flatMap(saved -> notifyChange(current, saved).thenReturn(new Assignment(
                        quoteRequest, subcontractor, saved, !current.subcontractorId().equals(saved.subcontractorId()))));
    }

    private Mono<Void> ensureChangeable(SiteEvaluation current, Instant startsAt) {
        if (current.status() == SiteEvaluationStatus.COMPLETED) {
            return Mono.error(new SiteEvaluationNotChangeableException(current.id()));
        }
        if (!startsAt.isAfter(clock.instant())) {
            return Mono.error(new RequestValidationException(Map.of(STARTS_AT_FIELD, STARTS_AT_IN_THE_PAST)));
        }
        return Mono.empty();
    }

    private Mono<Void> ensureAvailableExcept(Subcontractor subcontractor, Instant startsAt, Instant endsAt, int siteEvaluationId) {
        return siteEvaluations.existsBySubcontractorIdAndStartsAtBeforeAndEndsAtAfterAndIdNot(
                        subcontractor.id(), endsAt, startsAt, siteEvaluationId)
                .flatMap(booked -> booked ? Mono.error(new SubcontractorUnavailableException()) : Mono.empty());
    }

    private Mono<Void> notifyChange(SiteEvaluation before, SiteEvaluation after) {
        Instant now = clock.instant();
        if (!before.subcontractorId().equals(after.subcontractorId())) {
            return notifications.save(SubcontractorNotification.reassigned(
                    before.subcontractorId(), before.id(), before.startsAt(), now)).then();
        }
        if (!before.startsAt().equals(after.startsAt())) {
            return notifications.save(SubcontractorNotification.rescheduled(
                    before.subcontractorId(), before.id(), before.startsAt(), after.startsAt(), now)).then();
        }
        return Mono.empty();
    }

    private Mono<QuoteRequest> findNewRequest(String quoteRequestId) {
        return quoteRequests.findQuoteRequestByQuoteRequestId(quoteRequestId)
                .switchIfEmpty(Mono.error(new ResourceNotFoundException("Quote request not found: " + quoteRequestId)))
                .filter(quoteRequest -> quoteRequest.getStatus() == QuoteRequestStatus.SUBMITTED)
                .switchIfEmpty(Mono.error(new QuoteRequestAlreadyHandledException()));
    }

    private Mono<Subcontractor> lockActiveSubcontractor(int subcontractorId) {
        return subcontractors.findForUpdateById(subcontractorId)
                .filter(subcontractor -> subcontractor.active() && subcontractor.clerkUserId() != null)
                .switchIfEmpty(Mono.error(new SubcontractorNotAssignableException(subcontractorId)));
    }

    private Mono<Void> ensureAvailable(Subcontractor subcontractor, Instant startsAt, Instant endsAt) {
        return siteEvaluations.existsBySubcontractorIdAndStartsAtBeforeAndEndsAtAfter(subcontractor.id(), endsAt, startsAt)
                .flatMap(booked -> booked ? Mono.error(new SubcontractorUnavailableException()) : Mono.empty());
    }

    private Mono<QuoteRequest> markEvaluationScheduled(QuoteRequest quoteRequest) {
        quoteRequest.setStatus(QuoteRequestStatus.EVALUATION_SCHEDULED);
        return quoteRequests.save(quoteRequest);
    }

    private record Assignment(QuoteRequest quoteRequest, Subcontractor subcontractor, SiteEvaluation siteEvaluation,
                              boolean newAssignee) {
    }
}
