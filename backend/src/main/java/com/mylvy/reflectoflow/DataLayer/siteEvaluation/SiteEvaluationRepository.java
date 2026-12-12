package com.mylvy.reflectoflow.DataLayer.siteEvaluation;

import java.time.Instant;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.relational.core.sql.LockMode;
import org.springframework.data.relational.repository.Lock;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface SiteEvaluationRepository extends ReactiveCrudRepository<SiteEvaluation, Integer> {

    String SCHEDULED = """
            SELECT e.id, q.quote_request_id, q.name AS client_name, q.phone AS client_phone,
                   q.street, q.city, q.province, q.postal_code,
                   s.id AS subcontractor_id, s.full_name AS subcontractor_name, e.starts_at, e.ends_at
            FROM site_evaluations e
            JOIN quote_requests q ON q.id = e.quote_request_id
            JOIN subcontractors s ON s.id = e.subcontractor_id
            WHERE q.status = :status
            """;

    Mono<Boolean> existsBySubcontractorIdAndStartsAtBeforeAndEndsAtAfter(
            Integer subcontractorId, Instant endsAt, Instant startsAt);

    Mono<Boolean> existsBySubcontractorIdAndStartsAtBeforeAndEndsAtAfterAndIdNot(
            Integer subcontractorId, Instant endsAt, Instant startsAt, Integer id);

    @Lock(LockMode.PESSIMISTIC_WRITE)
    Mono<SiteEvaluation> findForUpdateById(int id);

    @Query(SCHEDULED + " AND e.starts_at >= :since ORDER BY e.starts_at, e.id")
    Flux<ScheduledSiteEvaluation> findScheduledSince(String status, Instant since);

    @Query(SCHEDULED + " AND e.subcontractor_id = :subcontractorId AND e.starts_at >= :since ORDER BY e.starts_at, e.id")
    Flux<ScheduledSiteEvaluation> findScheduledForSubcontractorSince(String status, int subcontractorId, Instant since);

    @Query(SCHEDULED + " AND e.id = :id")
    Mono<ScheduledSiteEvaluation> findScheduledById(String status, int id);
}
