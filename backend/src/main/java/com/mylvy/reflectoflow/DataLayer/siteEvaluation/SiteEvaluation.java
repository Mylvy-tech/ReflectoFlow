package com.mylvy.reflectoflow.DataLayer.siteEvaluation;

import java.math.BigDecimal;
import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

@Table("site_evaluations")
public record SiteEvaluation(
        @Id Integer id,
        Integer quoteRequestId,
        Integer subcontractorId,
        Instant startsAt,
        Instant endsAt,
        Instant assignedAt,
        SiteEvaluationStatus status,
        Instant completedAt,
        String installationDifficulty,
        @Column("estimated_hours") BigDecimal expectedWorkHours,
        @Column("notes") String siteNotes) {

    public static SiteEvaluation newAssignment(
            Integer quoteRequestId, Integer subcontractorId, Instant startsAt, Instant endsAt, Instant assignedAt) {
        return new SiteEvaluation(null, quoteRequestId, subcontractorId, startsAt, endsAt, assignedAt,
                SiteEvaluationStatus.IN_PROGRESS, null, null, null, null);
    }
}
