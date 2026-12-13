package com.mylvy.reflectoflow.DataLayer.subcontractorNotification;

import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

@Table("subcontractor_notifications")
public record SubcontractorNotification(
        @Id Integer id,
        Integer subcontractorId,
        Integer siteEvaluationId,
        NotificationKind kind,
        Instant previousStartsAt,
        Instant newStartsAt,
        Instant createdAt,
        Instant readAt) {

    public static SubcontractorNotification rescheduled(
            Integer subcontractorId, Integer siteEvaluationId, Instant previousStartsAt, Instant newStartsAt, Instant now) {
        return new SubcontractorNotification(null, subcontractorId, siteEvaluationId, NotificationKind.RESCHEDULED,
                previousStartsAt, newStartsAt, now, null);
    }

    public static SubcontractorNotification reassigned(
            Integer subcontractorId, Integer siteEvaluationId, Instant previousStartsAt, Instant now) {
        return new SubcontractorNotification(null, subcontractorId, siteEvaluationId, NotificationKind.REASSIGNED,
                previousStartsAt, null, now, null);
    }
}
