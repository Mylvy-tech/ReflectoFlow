package com.mylvy.reflectoflow.DataLayer.trackingLink;

import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface TrackingLinkRepository extends ReactiveCrudRepository<TrackingLink, Integer> {

    // Spring Data writes the SQL from the method name: SELECT ... WHERE token_hash = ?
    Mono<TrackingLink> findByTokenHash(String tokenHash);

    Flux<TrackingLink> findByQuoteRequestId(String quoteRequestId);
}
