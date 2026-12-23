package com.mylvy.reflectoflow.DataLayer.appointment;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

public record InstallationSlot(Instant startsAt, Instant endsAt) {
    // One shared installation calendar with two non-overlapping windows per business day.
    public static List<InstallationSlot> forDay(LocalDate date, ZoneId zone) {
        if (date.getDayOfWeek().getValue() > 5) return List.of();
        return List.of(window(date, zone, 8, 12), window(date, zone, 13, 17));
    }

    private static InstallationSlot window(LocalDate date, ZoneId zone, int start, int end) {
        return new InstallationSlot(date.atTime(start, 0).atZone(zone).toInstant(),
                date.atTime(end, 0).atZone(zone).toInstant());
    }
}
