package com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation;

import java.time.Instant;

public record SiteEvaluationSubmissionResponseDTO(
        SubmissionOutcome outcome,
        Instant completedAt,
        QuoteSummaryResponseDTO draftQuote,
        String failureCode,   // e.g. MISSING_FILM_PRICE, MISSING_LABOUR_RATE, QUOTE_CALCULATION_FAILED
        String failureDetail  // e.g. "SOLAR" for missing film price; null for labour rate
) {
}