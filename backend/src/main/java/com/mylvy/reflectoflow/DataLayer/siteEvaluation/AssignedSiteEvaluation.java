package com.mylvy.reflectoflow.DataLayer.siteEvaluation;

import java.math.BigDecimal;
import java.time.Instant;
import org.springframework.data.relational.core.mapping.Column;

public record AssignedSiteEvaluation(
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
        Instant completedAt,
        String installationDifficulty,
        @Column("estimated_hours") BigDecimal expectedWorkHours,
        @Column("notes") String siteNotes) {
}
