
package com.mylvy.reflectoflow.DataLayer.quote;

import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Mono;

public interface QuoteRepository
        extends ReactiveCrudRepository<QuoteEntity, Integer> {

    Mono<QuoteEntity> findBySiteEvaluationId(Integer siteEvaluationId);
}
