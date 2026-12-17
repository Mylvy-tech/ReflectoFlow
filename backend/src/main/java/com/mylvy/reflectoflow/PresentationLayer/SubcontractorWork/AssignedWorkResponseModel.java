
package com.mylvy.reflectoflow.PresentationLayer.SubcontractorWork;

import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.QuoteOutcomeStatus;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.SiteEvaluationStatus;
import java.time.Instant;
import com.mylvy.reflectoflow.PresentationLayer.SubcontractorWork.CompletedSiteEvaluationResponseModel;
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
        @JsonInclude(JsonInclude.Include.NON_NULL) CompletedSiteEvaluationResponseModel completedRecord,
        @JsonInclude(JsonInclude.Include.NON_NULL) QuoteOutcomeStatus quoteStatus
) {
}
