package com.mylvy.reflectoflow.DataLayer.Subcontractor;

import java.time.Instant;
import java.util.Collection;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.relational.core.sql.LockMode;
import org.springframework.data.relational.repository.Lock;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface SubcontractorRepository extends ReactiveCrudRepository<Subcontractor, Integer> {
    Mono<Boolean> existsByEmail(String email);

    Mono<Subcontractor> findByClerkUserId(String clerkUserId);

    Flux<Subcontractor> findByActiveTrueAndInvitationStatusInOrderByIdDesc(Collection<InvitationStatus> statuses);

    @Query("SELECT * FROM subcontractors WHERE active = TRUE AND clerk_user_id IS NOT NULL ORDER BY LOWER(full_name), id")
    Flux<Subcontractor> findLinkedActiveOrderByFullName();

    @Query("""
            SELECT s.* FROM subcontractors s
            WHERE s.active = TRUE AND s.clerk_user_id IS NOT NULL
              AND EXISTS (SELECT 1 FROM subcontractor_availabilities a
                          WHERE a.subcontractor_id = s.id AND a.starts_at <= :startsAt AND a.ends_at >= :endsAt)
              AND NOT EXISTS (SELECT 1 FROM site_evaluations e
                              WHERE e.subcontractor_id = s.id AND e.starts_at < :endsAt AND e.ends_at > :startsAt)
              AND NOT EXISTS (SELECT 1 FROM installations i
                              JOIN appointments p ON p.project_id = i.project_id
                              WHERE i.subcontractor_id = s.id AND i.status IN ('PLANNED', 'IN_PROGRESS')
                                AND p.starts_at < :endsAt AND p.ends_at > :startsAt)
            ORDER BY LOWER(s.full_name), s.id
            """)
    Flux<Subcontractor> findAvailableFor(Instant startsAt, Instant endsAt);

    // Serialize invitation retries and account linking on the same row.
    @Lock(LockMode.PESSIMISTIC_WRITE)
    Mono<Subcontractor> findForUpdateById(int id);
}
