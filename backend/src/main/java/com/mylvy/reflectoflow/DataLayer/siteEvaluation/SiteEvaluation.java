package com.mylvy.reflectoflow.DataLayer.siteEvaluation;

import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

@Table("site_evaluations")
public record SiteEvaluation(
        @Id Integer id,
        Integer quoteRequestId,
        Integer subcontractorId,
        Instant startsAt,
        Instant endsAt,
        Instant assignedAt,
        SiteEvaluationStatus status) {

    public static SiteEvaluation newAssignment(
            Integer quoteRequestId, Integer subcontractorId, Instant startsAt, Instant endsAt, Instant assignedAt) {
        return new SiteEvaluation(null, quoteRequestId, subcontractorId, startsAt, endsAt, assignedAt,
                SiteEvaluationStatus.IN_PROGRESS);
    }

    public SiteEvaluation withAssignment(Integer newSubcontractorId, Instant newStartsAt, Instant newEndsAt) {
        return new SiteEvaluation(id, quoteRequestId, newSubcontractorId, newStartsAt, newEndsAt, assignedAt, status);
    }
}
