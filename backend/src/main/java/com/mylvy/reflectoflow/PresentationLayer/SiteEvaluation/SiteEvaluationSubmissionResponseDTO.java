package com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation;

import java.time.Instant;
import java.util.Map;

public record SiteEvaluationSubmissionResponseDTO(SubmissionOutcome outcome, Instant completedAt,
                                                  QuoteSummaryResponseDTO draftQuote, Map<String, String> fieldErrors) {
}
