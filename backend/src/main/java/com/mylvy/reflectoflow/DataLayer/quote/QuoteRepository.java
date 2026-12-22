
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

    // US-18 AC 1: only a SENT quote that has not expired can be accepted. 0 rows means it was not.
    @Modifying
    @Query("""
            UPDATE quotes SET status = 'ACCEPTED', responded_at = :now
            WHERE id = :id AND status = 'SENT' AND expires_at > :now""")
    Mono<Integer> markAccepted(int id, Instant now);

    // US-18 AC 3: a SENT quote past its expiry date becomes EXPIRED
    @Modifying
    @Query("""
            UPDATE quotes SET status = 'EXPIRED'
            WHERE id = :id AND status = 'SENT' AND expires_at <= :now""")
    Mono<Integer> markExpired(int id, Instant now);
}
