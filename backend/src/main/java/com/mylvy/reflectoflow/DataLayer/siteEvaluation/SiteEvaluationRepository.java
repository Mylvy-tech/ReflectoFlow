package com.mylvy.reflectoflow.DataLayer.siteEvaluation;

import java.time.Instant;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.relational.core.sql.LockMode;
import org.springframework.data.relational.repository.Lock;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface SiteEvaluationRepository extends ReactiveCrudRepository<SiteEvaluation, Integer> {

    String SCHEDULED_WORK_COLUMNS = """
            SELECT e.id, q.quote_request_id, q.name AS client_name, q.phone AS client_phone,
                   q.street, q.city, q.province, q.postal_code, e.starts_at, e.ends_at, e.status
            """;

    String SCHEDULED_WORK_JOINS = """
            FROM site_evaluations e
            JOIN quote_requests q ON q.id = e.quote_request_id
            JOIN subcontractors s ON s.id = e.subcontractor_id
            """;

    String SCHEDULED = SCHEDULED_WORK_COLUMNS + """
            , s.id AS subcontractor_id, s.full_name AS subcontractor_name, e.completed_at
            """ + SCHEDULED_WORK_JOINS;

    Mono<Boolean> existsBySubcontractorIdAndStartsAtBeforeAndEndsAtAfter(
            Integer subcontractorId, Instant endsAt, Instant startsAt);

    Mono<Boolean> existsBySubcontractorIdAndStartsAtBeforeAndEndsAtAfterAndIdNot(
            Integer subcontractorId, Instant endsAt, Instant startsAt, Integer id);

    @Lock(LockMode.PESSIMISTIC_WRITE)
    Mono<SiteEvaluation> findForUpdateById(int id);

    @Query(SCHEDULED + " WHERE e.status = :status ORDER BY e.starts_at, e.id")
    Flux<ScheduledSiteEvaluation> findScheduledByStatus(String status);

    @Query(SCHEDULED + " WHERE e.status = :status AND e.id = :id")
    Mono<ScheduledSiteEvaluation> findScheduledByStatusAndId(String status, int id);

    @Query(SCHEDULED + """
             WHERE e.status = 'COMPLETED' AND e.subcontractor_id = :subcontractorId
            ORDER BY e.completed_at DESC NULLS LAST, e.id
            """)
    Flux<ScheduledSiteEvaluation> findCompletedForSubcontractor(int subcontractorId);

    @Query(SCHEDULED + """
             WHERE e.status = :status AND e.subcontractor_id = :subcontractorId AND e.starts_at >= :since
            ORDER BY e.starts_at, e.id
            """)
    Flux<ScheduledSiteEvaluation> findScheduledForSubcontractorSince(String status, int subcontractorId, Instant since);

    @Query(SCHEDULED_WORK_COLUMNS + """
            , e.completed_at, e.installation_difficulty, e.estimated_hours, e.notes
            """ + SCHEDULED_WORK_JOINS + " WHERE e.id = :id AND e.subcontractor_id = :subcontractorId")
    Mono<AssignedSiteEvaluation> findAssignedById(int id, int subcontractorId);
}
