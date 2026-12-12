package com.mylvy.reflectoflow.DataLayer.siteEvaluation;

import java.time.Instant;
import org.springframework.data.relational.core.sql.LockMode;
import org.springframework.data.relational.repository.Lock;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Mono;

public interface SiteEvaluationRepository extends ReactiveCrudRepository<SiteEvaluation, Integer> {

    Mono<Boolean> existsBySubcontractorIdAndStartsAtBeforeAndEndsAtAfter(Integer subcontractorId, Instant endsAt, Instant startsAt);

    @Lock(LockMode.PESSIMISTIC_WRITE)
    Mono<SiteEvaluation> findForUpdateById(int id);
}
