package com.mylvy.reflectoflow.DataLayer.subcontractorAvailability;

import java.time.Instant;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface SubcontractorAvailabilityRepository
        extends ReactiveCrudRepository<SubcontractorAvailability, Integer> {

    Flux<SubcontractorAvailability> findAllBySubcontractorIdAndEndsAtAfterOrderByStartsAtAscIdAsc(
            int subcontractorId, Instant after);

    Mono<SubcontractorAvailability> findByIdAndSubcontractorId(int id, int subcontractorId);
}
