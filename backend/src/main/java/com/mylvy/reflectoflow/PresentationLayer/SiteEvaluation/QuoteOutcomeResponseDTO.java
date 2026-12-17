package com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation;

import com.fasterxml.jackson.annotation.JsonInclude;

public record QuoteOutcomeResponseDTO(
        QuoteOutcomeStatus status,

        @JsonInclude(JsonInclude.Include.NON_NULL)
        QuoteDetailsResponseDTO draftQuote,

        @JsonInclude(JsonInclude.Include.NON_NULL)
        String failureCode,

        @JsonInclude(JsonInclude.Include.NON_NULL)
        String failureMessage
) {
}