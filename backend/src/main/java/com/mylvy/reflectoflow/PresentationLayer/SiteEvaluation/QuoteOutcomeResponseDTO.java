package com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation;

import com.fasterxml.jackson.annotation.JsonInclude;

public record QuoteOutcomeResponseDTO(
        Status status,
        @JsonInclude(JsonInclude.Include.NON_NULL) QuoteSummaryResponseDTO draftQuote) {

    public QuoteOutcomeResponseDTO {
        boolean consistent = switch (status) {
            case DRAFT_READY -> draftQuote != null && "DRAFT".equals(draftQuote.status());
            case CALCULATION_FAILED, UNKNOWN -> draftQuote == null;
            case null -> false;
        };
        if (!consistent) {
            status = Status.UNKNOWN;
            draftQuote = null;
        }
    }

    public enum Status {
        DRAFT_READY,
        CALCULATION_FAILED,
        UNKNOWN
    }
}
