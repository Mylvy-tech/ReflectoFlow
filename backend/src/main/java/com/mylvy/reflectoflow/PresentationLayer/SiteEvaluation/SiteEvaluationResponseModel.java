package com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation;

import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequestStatus;
import java.time.Instant;

public record SiteEvaluationResponseModel(
        String quoteRequestId,
        QuoteRequestStatus quoteRequestStatus,
        int subcontractorId,
        String subcontractorName,
        Instant startsAt,
        Instant endsAt) {
}
