package com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation;

import com.fasterxml.jackson.annotation.JsonInclude;

public record QuoteOutcomeResponseDTO(
        Status status,
        @JsonInclude(JsonInclude.Include.NON_NULL) QuoteSummaryResponseDTO draftQuote) {

    public enum Status {
        DRAFT_READY,
        CALCULATION_FAILED,
        UNKNOWN
    }
}
