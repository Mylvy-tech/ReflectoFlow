package com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;

public record QuoteOutcomeResponseDTO(
        QuoteOutcomeStatus status,
        @JsonInclude(JsonInclude.Include.NON_NULL)
        QuoteDetailsResponseDTO draftQuote,
        @JsonInclude(JsonInclude.Include.NON_NULL)
        SentQuote sentQuote
) {
    public QuoteOutcomeResponseDTO(QuoteOutcomeStatus status, QuoteDetailsResponseDTO draftQuote) {
        this(status, draftQuote, null);
    }

    public record SentQuote(int quoteId, Instant sentAt, Instant expiresAt) {}
}
