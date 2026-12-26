package com.mylvy.reflectoflow.DataLayer.appointment;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.stream.IntStream;

public record InstallationSlot(Instant startsAt, Instant endsAt) {
    private static final int OPEN_HOUR = 8;
    private static final int CLOSE_HOUR = 17;
    private static final BigDecimal WORKDAY_HOURS = BigDecimal.valueOf(CLOSE_HOUR - OPEN_HOUR);

    public static boolean fitsWorkday(BigDecimal labourHours) {
        return labourHours.signum() > 0 && labourHours.compareTo(WORKDAY_HOURS) <= 0;
    }

    public static List<InstallationSlot> forDay(LocalDate date, ZoneId zone, BigDecimal labourHours) {
        if (date.getDayOfWeek().getValue() > 5 || !fitsWorkday(labourHours)) return List.of();
        // Quotes store hundredths of an hour, so even the smallest increment is an exact 36 seconds.
        long seconds = labourHours.multiply(BigDecimal.valueOf(3600)).longValueExact();
        Instant closing = date.atTime(CLOSE_HOUR, 0).atZone(zone).toInstant();
        return IntStream.range(OPEN_HOUR, CLOSE_HOUR)
                .mapToObj(hour -> date.atTime(hour, 0).atZone(zone))
                .map(start -> new InstallationSlot(start.toInstant(), start.toInstant().plusSeconds(seconds)))
                .takeWhile(slot -> !slot.endsAt().isAfter(closing))
                .toList();
    }

    public boolean overlaps(Appointment appointment) {
        return startsAt.isBefore(appointment.endsAt()) && endsAt.isAfter(appointment.startsAt());
    }
}
