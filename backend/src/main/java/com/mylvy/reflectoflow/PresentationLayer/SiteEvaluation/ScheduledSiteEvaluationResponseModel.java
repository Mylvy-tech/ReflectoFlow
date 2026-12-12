package com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation;

import java.time.Instant;

public record ScheduledSiteEvaluationResponseModel(
        int id,
        String quoteRequestId,
        String clientName,
        String street,
        String city,
        String province,
        String postalCode,
        int subcontractorId,
        String subcontractorName,
        Instant startsAt,
        Instant endsAt) {
}
