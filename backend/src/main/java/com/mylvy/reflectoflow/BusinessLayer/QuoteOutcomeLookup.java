
package com.mylvy.reflectoflow.BusinessLayer;

import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.QuoteOutcomeResponseDTO;
import reactor.core.publisher.Mono;

public interface QuoteOutcomeLookup {

    /**
     * Reads the outcome for a saved evaluation without starting calculation or writing data.
     * DRAFT_READY includes the linked DRAFT quote summary. CALCULATION_FAILED requires a
     * persisted failure result. Return UNKNOWN or an empty Mono when neither applies,
     * including when the linked quote has been sent.
     */
    Mono<QuoteOutcomeResponseDTO> findQuoteOutcome(int siteEvaluationId);
}
