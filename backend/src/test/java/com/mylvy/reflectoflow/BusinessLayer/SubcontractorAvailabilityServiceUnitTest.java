package com.mylvy.reflectoflow.BusinessLayer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.mylvy.reflectoflow.DataLayer.Subcontractor.InvitationStatus;
import com.mylvy.reflectoflow.DataLayer.Subcontractor.Subcontractor;
import com.mylvy.reflectoflow.DataLayer.subcontractorAvailability.SubcontractorAvailability;
import com.mylvy.reflectoflow.DataLayer.subcontractorAvailability.SubcontractorAvailabilityRepository;
import com.mylvy.reflectoflow.Exceptions.Exceptions.RequestValidationException;
import com.mylvy.reflectoflow.Exceptions.Exceptions.ResourceNotFoundException;
import com.mylvy.reflectoflow.MappingLayer.SubcontractorAvailability.SubcontractorAvailabilityResponseMapper;
import com.mylvy.reflectoflow.PresentationLayer.SubcontractorAvailability.SubcontractorAvailabilityRequestModel;
import com.mylvy.reflectoflow.configuration.BusinessDay;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mapstruct.factory.Mappers;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

class SubcontractorAvailabilityServiceUnitTest {

    private static final Instant NOW = Instant.parse("2026-12-08T14:00:00Z");
    private static final LocalDate TODAY_IN_MONTREAL = LocalDate.parse("2026-12-08");
    private static final String BUSINESS_TIME_ZONE = "America/Toronto";
    private static final String CLERK_USER_ID = "user_camille";
    private static final int SUBCONTRACTOR_ID = 7;

    private final SubcontractorService subcontractorService = mock(SubcontractorService.class);
    private final SubcontractorAvailabilityRepository availabilities = mock(SubcontractorAvailabilityRepository.class);

    private SubcontractorAvailabilityServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new SubcontractorAvailabilityServiceImpl(
                subcontractorService,
                availabilities,
                Mappers.getMapper(SubcontractorAvailabilityResponseMapper.class),
                new BusinessDay(Clock.fixed(NOW, ZoneOffset.UTC), BUSINESS_TIME_ZONE));
        when(subcontractorService.getActiveLinkedSubcontractor(CLERK_USER_ID))
                .thenReturn(Mono.just(new Subcontractor(SUBCONTRACTOR_ID, "Camille Martin", "camille@example.com",
                        "5145550100", true, CLERK_USER_ID, InvitationStatus.SENT, "inv_7")));
    }

    private static SubcontractorAvailabilityRequestModel slot(LocalDate date, String start, String end) {
        return new SubcontractorAvailabilityRequestModel(date, LocalTime.parse(start), LocalTime.parse(end));
    }

    @Test
    void aSlotLaterToday_isSavedAtTheBusinessTimeZone() {
        when(availabilities.save(any())).thenAnswer(call -> {
            SubcontractorAvailability saved = call.getArgument(0);
            return Mono.just(new SubcontractorAvailability(3, saved.subcontractorId(), saved.startsAt(), saved.endsAt()));
        });

        StepVerifier.create(service.addAvailability(CLERK_USER_ID, slot(TODAY_IN_MONTREAL, "10:00", "12:30")))
                .assertNext(availability -> {
                    assertThat(availability.id()).isEqualTo(3);
                    assertThat(availability.startsAt()).isEqualTo(Instant.parse("2026-12-08T15:00:00Z"));
                    assertThat(availability.endsAt()).isEqualTo(Instant.parse("2026-12-08T17:30:00Z"));
                })
                .verifyComplete();
        verify(availabilities).save(new SubcontractorAvailability(null, SUBCONTRACTOR_ID,
                Instant.parse("2026-12-08T15:00:00Z"), Instant.parse("2026-12-08T17:30:00Z")));
    }

    static Stream<Arguments> invalidSlots() {
        return Stream.of(
                Arguments.of(slot(TODAY_IN_MONTREAL.plusDays(1), "12:00", "10:00"),
                        Map.of("endTime", "availability.endTime.beforeStart")),
                Arguments.of(slot(TODAY_IN_MONTREAL.plusDays(1), "10:00", "10:00"),
                        Map.of("endTime", "availability.endTime.beforeStart")),
                Arguments.of(slot(TODAY_IN_MONTREAL.minusDays(1), "10:00", "12:00"),
                        Map.of("date", "availability.date.past")),
                Arguments.of(slot(TODAY_IN_MONTREAL, "09:00", "12:00"),
                        Map.of("startTime", "availability.startTime.past")),
                Arguments.of(slot(TODAY_IN_MONTREAL.minusDays(1), "12:00", "10:00"),
                        Map.of("date", "availability.date.past", "endTime", "availability.endTime.beforeStart")));
    }

    @ParameterizedTest
    @MethodSource("invalidSlots")
    void anInvalidSlot_isRejectedWithTheFieldErrors_andNothingIsSaved(
            SubcontractorAvailabilityRequestModel request, Map<String, String> expectedErrors) {

        StepVerifier.create(service.addAvailability(CLERK_USER_ID, request))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOfSatisfying(RequestValidationException.class, invalid ->
                                assertThat(invalid.getMessageKeyByField()).isEqualTo(expectedErrors)))
                .verify();
        verify(availabilities, never()).save(any());
    }

    @Test
    void anAvailabilityOfAnotherSubcontractor_isNotFound_andNotRemoved() {
        when(availabilities.findByIdAndSubcontractorId(9, SUBCONTRACTOR_ID)).thenReturn(Mono.empty());

        StepVerifier.create(service.removeAvailability(CLERK_USER_ID, 9))
                .expectError(ResourceNotFoundException.class)
                .verify();
        verify(availabilities, never()).delete(any());
    }
}
