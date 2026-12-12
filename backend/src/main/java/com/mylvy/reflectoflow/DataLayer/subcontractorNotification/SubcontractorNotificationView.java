package com.mylvy.reflectoflow.DataLayer.subcontractorNotification;

import java.time.Instant;

public record SubcontractorNotificationView(
        Integer id,
        String kind,
        Integer siteEvaluationId,
        Instant previousStartsAt,
        Instant newStartsAt,
        Instant createdAt,
        String street,
        String city,
        String province,
        String postalCode) {
}
