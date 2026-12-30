package com.mylvy.reflectoflow.DataLayer.quoteRequest;

import java.util.Collection;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
public interface QuoteRequestRepository extends ReactiveCrudRepository<QuoteRequest, Integer> {

    @Query("SELECT * FROM quote_requests WHERE quote_request_id = :quoteRequestId")
    Mono<QuoteRequest> findQuoteRequestByQuoteRequestId(@Param("quoteRequestId") String quoteRequestId);

    Flux<QuoteRequest> findAllByStatusOrderByRequestedAtDesc(QuoteRequestStatus status);

    // US-11: the emails must already be in lower case and without spaces around them
    @Query("SELECT * FROM quote_requests WHERE LOWER(TRIM(email)) IN (:emails) ORDER BY requested_at DESC, id DESC")
    Flux<QuoteRequest> findAllByEmails(@Param("emails") Collection<String> emails);

}
