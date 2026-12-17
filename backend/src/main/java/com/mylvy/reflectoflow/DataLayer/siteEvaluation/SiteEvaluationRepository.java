
package com.mylvy.reflectoflow.DataLayer.siteEvaluation;

import java.time.Instant;

import org.springframework.data.domain.Sort;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.relational.core.sql.LockMode;
import org.springframework.data.relational.repository.Lock;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface SiteEvaluationRepository extends ReactiveCrudRepository<SiteEvaluation, Integer> {


    Mono<Boolean> existsBySubcontractorIdAndStartsAtBeforeAndEndsAtAfter(
            Integer subcontractorId, Instant endsAt, Instant startsAt);

    Mono<Boolean> existsBySubcontractorIdAndStartsAtBeforeAndEndsAtAfterAndIdNot(
            Integer subcontractorId, Instant endsAt, Instant startsAt, Integer id);

    @Lock(LockMode.PESSIMISTIC_WRITE)
    Mono<SiteEvaluation> findForUpdateById(int id);

    Flux<SiteEvaluation> findAllByStatusOrderByStartsAtAscIdAsc(SiteEvaluationStatus status);

    Mono<SiteEvaluation> findByIdAndStatus(int id, SiteEvaluationStatus status);

    Flux<SiteEvaluation> findAllBySubcontractorIdAndStatus(
            int subcontractorId, SiteEvaluationStatus status, Sort sort);

    Flux<SiteEvaluation> findAllBySubcontractorIdAndStatusAndStartsAtGreaterThanEqual(
            int subcontractorId, SiteEvaluationStatus status, Instant since, Sort sort);

    Mono<SiteEvaluation> findByIdAndSubcontractorId(int id, int subcontractorId);

    // US-28: the evaluation of one quote request (at most one: quote_request_id is UNIQUE)
    Mono<SiteEvaluation> findByQuoteRequestId(Integer quoteRequestId);


}
