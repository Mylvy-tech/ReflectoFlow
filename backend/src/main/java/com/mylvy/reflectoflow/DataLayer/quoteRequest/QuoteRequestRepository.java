package com.mylvy.reflectoflow.DataLayer.quoteRequest;

import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Mono;

public interface QuoteRequestRepository extends ReactiveCrudRepository<QuoteRequest, Integer> {
    Mono<QuoteRequest> findByQuoteRequestIdentifier_QuoteRequestId(String quoteRequestId);
}
