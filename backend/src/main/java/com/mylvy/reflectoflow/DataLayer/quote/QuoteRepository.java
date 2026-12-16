
package com.mylvy.reflectoflow.DataLayer.quote;

import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Mono;
import java.time.Instant;
import org.springframework.data.r2dbc.repository.Modifying;
import org.springframework.data.r2dbc.repository.Query;

public interface QuoteRepository
        extends ReactiveCrudRepository<QuoteEntity, Integer> {

    Mono<QuoteEntity> findBySiteEvaluationId(Integer siteEvaluationId);

    String ASSIGNED = """
            SELECT e.id FROM site_evaluations e
            JOIN subcontractors s ON s.id = e.subcontractor_id
            WHERE s.active = TRUE AND s.clerk_user_id = :subject
            """;

    @Query("SELECT * FROM quotes WHERE id = :id AND site_evaluation_id IN (" + ASSIGNED + ")")
    Mono<QuoteEntity> findAssigned(int id, String subject);

    @Modifying
    @Query("""
            UPDATE quotes SET status = 'SENT', sent_at = :sentAt, expires_at = :expiry
            WHERE id = :id AND status IN ('DRAFT', 'REVIEWED')
            AND site_evaluation_id IN (""" + ASSIGNED + ")")
    Mono<Integer> markSent(int id, String subject, Instant sentAt, Instant expiry);

    @Query("""
            SELECT q.* FROM quotes q
            JOIN site_evaluations e ON e.id = q.site_evaluation_id
            JOIN quote_requests r ON r.id = e.quote_request_id
            WHERE r.quote_request_id = :requestId AND q.status = 'SENT'
            """)
    Mono<QuoteEntity> findSent(String requestId);
}
