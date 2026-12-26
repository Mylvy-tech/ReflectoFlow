package com.mylvy.reflectoflow.DataLayer.appointment;

import java.math.BigDecimal;
import java.time.Duration;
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
        var slots = InstallationSlot.forDay(date, TORONTO, BigDecimal.valueOf(4));
        assertThat(slots).hasSize(6);
        for (int hour = 0; hour < slots.size(); hour++) {
            assertThat(slots.get(hour)).isEqualTo(new InstallationSlot(
                    utc(date, open).plusSeconds(hour * 3600L), utc(date, noon).plusSeconds(hour * 3600L)));
        }
        assertThat(slots.getLast()).isEqualTo(new InstallationSlot(utc(date, afternoon), utc(date, close)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"2027-03-13", "2027-03-14"})
    void weekendsHaveNoInstallationWindows(LocalDate date) {
        assertThat(InstallationSlot.forDay(date, TORONTO, BigDecimal.ONE)).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({"0.01, 36, 9", "1.00, 3600, 9", "2.50, 9000, 7", "9.00, 32400, 1", "9.01, 32436, 0"})
    void quoteDeterminesExactDurationAndLastPossibleStart(BigDecimal hours, int seconds, int slotCount) {
        var date = LocalDate.of(2027, 3, 15);
        var slots = InstallationSlot.forDay(date, TORONTO, hours);

        assertThat(slots).hasSize(slotCount).allSatisfy(slot -> {
            assertThat(Duration.between(slot.startsAt(), slot.endsAt())).isEqualTo(Duration.ofSeconds(seconds));
            assertThat(slot.endsAt()).isBeforeOrEqualTo(date.atTime(17, 0).atZone(TORONTO).toInstant());
        });
    }

    private Instant utc(LocalDate date, String time) {
        return Instant.parse(date + "T" + time + ":00Z");
    }
}
