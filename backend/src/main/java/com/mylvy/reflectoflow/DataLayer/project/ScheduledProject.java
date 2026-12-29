package com.mylvy.reflectoflow.DataLayer.project;

import java.time.Instant;

public record ScheduledProject(int projectId, int quoteId, String clientName, String street,
                               String city, String province, String postalCode, Instant startsAt, Instant endsAt) {
}
