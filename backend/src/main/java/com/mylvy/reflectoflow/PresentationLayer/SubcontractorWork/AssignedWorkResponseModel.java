package com.mylvy.reflectoflow.PresentationLayer.SubcontractorWork;

import java.time.Instant;

public record AssignedWorkResponseModel(
        WorkType type,
        int id,
        String clientName,
        String clientPhone,
        String street,
        String city,
        String province,
        String postalCode,
        Instant startsAt,
        Instant endsAt) {
}
