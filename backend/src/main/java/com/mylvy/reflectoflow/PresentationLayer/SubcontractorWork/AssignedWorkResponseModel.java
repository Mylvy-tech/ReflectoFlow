
package com.mylvy.reflectoflow.PresentationLayer.SubcontractorWork;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.SiteEvaluationStatus;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.CompletedSiteEvaluationResponseModel;
import java.time.Instant;

public record AssignedWorkResponseModel(
        WorkType type,
        int id,
        String quoteRequestId,
        String clientName,
        String clientPhone,
        String street,
        String city,
        String province,
        String postalCode,
        Instant startsAt,
        Instant endsAt,
        SiteEvaluationStatus status,
        @JsonInclude(JsonInclude.Include.NON_NULL) Instant completedAt,
        @JsonInclude(JsonInclude.Include.NON_NULL) CompletedSiteEvaluationResponseModel completedRecord
) {
}
