package com.mylvy.reflectoflow.BusinessLayer;

import com.mylvy.reflectoflow.DataLayer.siteEvaluation.QuoteOutcomeResponseDTO;
import reactor.core.publisher.Mono;

public interface QuoteOutcomeLookup {
    Mono<QuoteOutcomeResponseDTO> findQuoteOutcome(int siteEvaluationId);
}
