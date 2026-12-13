package com.mylvy.reflectoflow.PresentationLayer.SubcontractorWork;

import com.mylvy.reflectoflow.DataLayer.subcontractorNotification.NotificationKind;
import java.time.Instant;

public record NotificationResponseModel(
        int id,
        NotificationKind kind,
        int siteEvaluationId,
        String street,
        String city,
        String province,
        String postalCode,
        Instant previousStartsAt,
        Instant newStartsAt,
        Instant createdAt) {
}
