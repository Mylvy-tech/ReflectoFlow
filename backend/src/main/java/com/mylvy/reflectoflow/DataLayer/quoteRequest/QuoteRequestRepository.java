package com.mylvy.reflectoflow.DataLayer.quoteRequest;

import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
public interface QuoteRequestRepository extends ReactiveCrudRepository<QuoteRequest, Integer> {

    @Query("SELECT * FROM quote_requests WHERE quote_request_id = :quoteRequestId")
    Mono<QuoteRequest> findQuoteRequestByQuoteRequestId(@Param("quoteRequestId") String quoteRequestId);

    Flux<QuoteRequest> findAllByName(String name);

    Flux<QuoteRequest> findAllByEmail(String email);
}
