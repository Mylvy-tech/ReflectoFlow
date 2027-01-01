package com.mylvy.reflectoflow.DataLayer.subcontractorAvailability;

import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

@Table("subcontractor_availabilities")
public record SubcontractorAvailability(
        @Id Integer id,
        int subcontractorId,
        Instant startsAt,
        Instant endsAt) {
}
