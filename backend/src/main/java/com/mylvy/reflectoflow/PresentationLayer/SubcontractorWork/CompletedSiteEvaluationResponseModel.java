package com.mylvy.reflectoflow.PresentationLayer.SubcontractorWork;

import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.QuoteOutcomeResponseDTO;
import java.math.BigDecimal;
import java.util.List;

public record CompletedSiteEvaluationResponseModel(
        List<WindowMeasurementResponseModel> windowMeasurements,
        String installationDifficulty,
        BigDecimal expectedWorkHours,
        String siteNotes,
        QuoteOutcomeResponseDTO quoteOutcome) {
}
