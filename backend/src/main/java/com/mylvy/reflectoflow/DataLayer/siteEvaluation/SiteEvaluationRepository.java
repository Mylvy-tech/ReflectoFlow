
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

    String SCHEDULED = """
            SELECT
                e.id,
                qr.id AS quote_request_id,
                qr.client_name,
                qr.client_phone,
                qr.street,
                qr.city,
                qr.province,
                qr.postal_code,
                e.subcontractor_id,
                s.name AS subcontractor_name,
                e.starts_at,
                e.ends_at,
                e.status
            FROM site_evaluations e
            JOIN quote_requests qr ON qr.id = e.quote_request_id
            LEFT JOIN subcontractors s ON s.id = e.subcontractor_id
            """;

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

    @Query(SCHEDULED + " WHERE e.id = :id AND e.subcontractor_id = :subcontractorId")
    Mono<ScheduledSiteEvaluation> findAssignedById(int id, int subcontractorId);

    @Query(SCHEDULED + """
            WHERE e.status = 'COMPLETED'
              AND e.subcontractor_id = :subcontractorId
            ORDER BY e.ends_at DESC, e.id DESC
            """)
    Flux<ScheduledSiteEvaluation> findCompletedForSubcontractor(int subcontractorId);
}
