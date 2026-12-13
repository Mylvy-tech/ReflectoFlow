package com.mylvy.reflectoflow.configuration;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class BusinessDay {

    private final Clock clock;
    private final ZoneId zone;

    public BusinessDay(Clock clock, @Value("${app.time-zone}") String timeZone) {
        this.clock = clock;
        this.zone = ZoneId.of(timeZone);
    }

    public Instant startOfToday() {
        return LocalDate.now(clock.withZone(zone)).atStartOfDay(zone).toInstant();
    }
}
