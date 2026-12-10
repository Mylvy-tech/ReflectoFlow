package com.mylvy.reflectoflow.BusinessLayer;

import com.mylvy.reflectoflow.DataLayer.Subcontractor.Subcontractor;
import com.mylvy.reflectoflow.DataLayer.Subcontractor.SubcontractorRepository;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequest;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequestRepository;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequestStatus;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.SiteEvaluation;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.SiteEvaluationRepository;
import com.mylvy.reflectoflow.Exceptions.Exceptions.QuoteRequestAlreadyHandledException;
import com.mylvy.reflectoflow.Exceptions.Exceptions.RequestValidationException;
import com.mylvy.reflectoflow.Exceptions.Exceptions.ResourceNotFoundException;
import com.mylvy.reflectoflow.Exceptions.Exceptions.SubcontractorNotAssignableException;
import com.mylvy.reflectoflow.Exceptions.Exceptions.SubcontractorUnavailableException;
import com.mylvy.reflectoflow.MappingLayer.SiteEvaluation.SiteEvaluationResponseMapper;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.AssignableSubcontractorResponseModel;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.SiteEvaluationRequestModel;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.SiteEvaluationResponseModel;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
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

    private final QuoteRequestRepository quoteRequests;
    private final SubcontractorRepository subcontractors;
    private final SiteEvaluationRepository siteEvaluations;
    private final SiteEvaluationResponseMapper responseMapper;
    private final TransactionalOperator transactions;
    private final Clock clock;
    private final Duration evaluationDuration;

    public SiteEvaluationServiceImpl(QuoteRequestRepository quoteRequests,
                                     SubcontractorRepository subcontractors,
                                     SiteEvaluationRepository siteEvaluations,
                                     SiteEvaluationResponseMapper responseMapper,
                                     TransactionalOperator transactions,
                                     Clock clock,
                                     @Value("${app.site-evaluation.duration-minutes}") long durationMinutes) {
        this.quoteRequests = quoteRequests;
        this.subcontractors = subcontractors;
        this.siteEvaluations = siteEvaluations;
        this.responseMapper = responseMapper;
        this.transactions = transactions;
        this.clock = clock;
        this.evaluationDuration = Duration.ofMinutes(durationMinutes);
    }

    @Override
    public Flux<AssignableSubcontractorResponseModel> getAssignableSubcontractors() {
        return subcontractors.findActiveOrderByFullName()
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

        Mono<SiteEvaluationResponseModel> assignment = findNewRequest(quoteRequestId)
                .flatMap(quoteRequest -> lockActiveSubcontractor(request.getSubcontractorId())
                        .flatMap(subcontractor -> ensureAvailable(subcontractor, startsAt, endsAt)
                                .then(Mono.defer(() -> siteEvaluations.save(SiteEvaluation.newAssignment(
                                        quoteRequest.getId(), subcontractor.id(), startsAt, endsAt, clock.instant()))))
                                .flatMap(saved -> markEvaluationScheduled(quoteRequest)
                                        .map(updated -> responseMapper.toResponse(updated, subcontractor, saved)))));

        return transactions.transactional(assignment)
                .onErrorMap(DuplicateKeyException.class, QuoteRequestAlreadyHandledException::new);
    }

    private Mono<QuoteRequest> findNewRequest(String quoteRequestId) {
        return quoteRequests.findQuoteRequestByQuoteRequestId(quoteRequestId)
                .switchIfEmpty(Mono.error(new ResourceNotFoundException("Quote request not found: " + quoteRequestId)))
                .filter(quoteRequest -> quoteRequest.getStatus() == QuoteRequestStatus.SUBMITTED)
                .switchIfEmpty(Mono.error(new QuoteRequestAlreadyHandledException()));
    }

    private Mono<Subcontractor> lockActiveSubcontractor(int subcontractorId) {
        return subcontractors.findForUpdateById(subcontractorId)
                .filter(Subcontractor::active)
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
}
