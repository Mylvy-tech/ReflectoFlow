package com.mylvy.reflectoflow.DataLayer.Subcontractor;

import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Mono;

public interface SubcontractorRepository extends ReactiveCrudRepository<Subcontractor, Integer> {
    Mono<Boolean> existsByEmail(String email);
}
