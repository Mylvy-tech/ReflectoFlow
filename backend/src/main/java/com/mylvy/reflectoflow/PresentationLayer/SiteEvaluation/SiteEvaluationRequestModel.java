package com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation;

import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import lombok.Data;

@Data
public class SiteEvaluationRequestModel {

    @NotNull(message = "siteEvaluation.subcontractorId.required")
    private Integer subcontractorId;

    @NotNull(message = "siteEvaluation.startsAt.required")
    private Instant startsAt;
}
