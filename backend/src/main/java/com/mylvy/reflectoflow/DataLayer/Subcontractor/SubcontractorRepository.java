package com.mylvy.reflectoflow.DataLayer.Subcontractor;

import org.springframework.data.relational.core.sql.LockMode;
import org.springframework.data.relational.repository.Lock;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Mono;

public interface SubcontractorRepository extends ReactiveCrudRepository<Subcontractor, Integer> {
    Mono<Boolean> existsByEmail(String email);

    @Lock(LockMode.PESSIMISTIC_WRITE)
    Mono<Subcontractor> findForInvitationUpdateById(int id);
}
