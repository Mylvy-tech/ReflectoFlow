package com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation;

import com.mylvy.reflectoflow.DataLayer.siteEvaluation.QuoteOutcomeResponseDTO;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record CompletedSiteEvaluationResponseModel(
        Instant completedAt,
        String installationDifficulty,
        BigDecimal expectedWorkHours,
        String siteNotes,
        List<WindowMeasurementResponseDTO> windowMeasurements,
        QuoteOutcomeResponseDTO quoteOutcome
) {
}