
package com.mylvy.reflectoflow.DataLayer.quote;

import org.springframework.data.repository.reactive.ReactiveCrudRepository;

public interface QuoteCalculationFailureRepository
        extends ReactiveCrudRepository<QuoteCalculationFailure, Integer> {
}
