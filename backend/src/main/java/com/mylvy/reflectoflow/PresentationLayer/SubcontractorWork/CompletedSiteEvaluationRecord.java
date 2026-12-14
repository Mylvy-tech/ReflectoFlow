package com.mylvy.reflectoflow.PresentationLayer.SubcontractorWork;

import java.math.BigDecimal;
import java.util.List;

public record CompletedSiteEvaluationRecord(
        List<WindowMeasurementResponseModel> windowMeasurements,
        String installationDifficulty,
        BigDecimal expectedWorkHours,
        String siteNotes) {
}
