package com.mylvy.reflectoflow.DataLayer.quoteRequest;

import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface QuoteRequestRepository extends ReactiveCrudRepository<QuoteRequest, Integer> {
    Mono<QuoteRequest> findByQuoteRequestIdentifier_QuoteRequestId(String quoteRequestId);

    Flux<QuoteRequest> findAllByStatusOrderByRequestedAtDesc(QuoteRequestStatus status);
}
