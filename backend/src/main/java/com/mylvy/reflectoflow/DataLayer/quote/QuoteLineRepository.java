
package com.mylvy.reflectoflow.DataLayer.quote;

import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;

public interface QuoteLineRepository
        extends ReactiveCrudRepository<QuoteLine, Integer> {

    Flux<QuoteLine> findAllByQuoteId(Integer quoteId);
}
