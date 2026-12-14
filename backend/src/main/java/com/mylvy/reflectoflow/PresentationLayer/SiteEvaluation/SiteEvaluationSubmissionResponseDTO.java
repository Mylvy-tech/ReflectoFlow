package com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation;

import java.time.Instant;

public record SiteEvaluationSubmissionResponseDTO(SubmissionOutcome outcome, Instant completedAt,
                                                  QuoteSummaryResponseDTO draftQuote) {
}
