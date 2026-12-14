package com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation;

import java.math.BigDecimal;
import java.util.List;

public record SiteEvaluationSubmissionRequest(List<WindowMeasurementRequestDto> windowMeasurements,
                                              String installationDifficulty, BigDecimal expectedWorkHours,
                                              String siteNotes) {
}
