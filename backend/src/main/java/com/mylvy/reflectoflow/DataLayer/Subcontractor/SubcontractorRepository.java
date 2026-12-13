package com.mylvy.reflectoflow.DataLayer.Subcontractor;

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

    // Serialize invitation retries and account linking on the same row.
    @Lock(LockMode.PESSIMISTIC_WRITE)
    Mono<Subcontractor> findForUpdateById(int id);
}
