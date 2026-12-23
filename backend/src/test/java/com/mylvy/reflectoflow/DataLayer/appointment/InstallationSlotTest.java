package com.mylvy.reflectoflow.DataLayer.appointment;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class InstallationSlotTest {
    private static final ZoneId TORONTO = ZoneId.of("America/Toronto");

    @ParameterizedTest
    @CsvSource({
            "2027-03-12, 13:00, 17:00, 18:00, 22:00",
            "2027-03-15, 12:00, 16:00, 17:00, 21:00"
    })
    void localWindowsStayTheSameAcrossTheDaylightSavingChange(
            LocalDate date, String open, String noon, String afternoon, String close) {
        assertThat(InstallationSlot.forDay(date, TORONTO)).containsExactly(
                new InstallationSlot(utc(date, open), utc(date, noon)),
                new InstallationSlot(utc(date, afternoon), utc(date, close)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"2027-03-13", "2027-03-14"})
    void weekendsHaveNoInstallationWindows(LocalDate date) {
        assertThat(InstallationSlot.forDay(date, TORONTO)).isEmpty();
    }

    private Instant utc(LocalDate date, String time) {
        return Instant.parse(date + "T" + time + ":00Z");
    }
}
