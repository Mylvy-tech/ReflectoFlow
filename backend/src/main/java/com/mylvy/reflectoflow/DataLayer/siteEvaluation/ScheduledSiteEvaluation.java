package com.mylvy.reflectoflow.DataLayer.siteEvaluation;

import java.time.Instant;

public record ScheduledSiteEvaluation(
        Integer id,
        String quoteRequestId,
        String clientName,
        String clientPhone,
        String street,
        String city,
        String province,
        String postalCode,
        Integer subcontractorId,
        String subcontractorName,
        Instant startsAt,
        Instant endsAt,
        SiteEvaluationStatus status,
        Instant completedAt) {
}
