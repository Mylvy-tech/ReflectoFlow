package com.mylvy.reflectoflow.BusinessLayer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.mylvy.reflectoflow.DataLayer.Subcontractor.InvitationStatus;
import com.mylvy.reflectoflow.DataLayer.Subcontractor.Subcontractor;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.AssignedSiteEvaluation;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.SiteEvaluation;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.SiteEvaluationStatus;
import com.mylvy.reflectoflow.DataLayer.subcontractorNotification.NotificationKind;
import com.mylvy.reflectoflow.DataLayer.subcontractorNotification.SubcontractorNotificationRepository;
import com.mylvy.reflectoflow.DataLayer.subcontractorNotification.SubcontractorNotificationView;
import com.mylvy.reflectoflow.Exceptions.Exceptions.ResourceNotFoundException;
import com.mylvy.reflectoflow.Exceptions.Exceptions.SubcontractorAccountLinkDeniedException;
import com.mylvy.reflectoflow.MappingLayer.SubcontractorWork.SubcontractorWorkResponseMapper;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.QuoteDetailsResponseDTO;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.QuoteOutcomeResponseDTO;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.QuoteOutcomeStatus;
import com.mylvy.reflectoflow.PresentationLayer.SubcontractorWork.WorkType;
import com.mylvy.reflectoflow.TestData;
import com.mylvy.reflectoflow.configuration.BusinessDay;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mapstruct.factory.Mappers;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

class SubcontractorWorkServiceUnitTest {

    private static final Instant NOW = Instant.parse("2026-12-08T14:00:00Z");
    private static final Instant START_OF_TODAY_IN_MONTREAL =
            Instant.parse("2026-12-08T05:00:00Z");
    private static final String CLERK_USER_ID = "user_camille";
    private static final int SUBCONTRACTOR_ID = 7;

    private final SubcontractorService subcontractorService =
            mock(SubcontractorService.class);

    private final SiteEvaluationService siteEvaluationService =
            mock(SiteEvaluationService.class);

    private final SubcontractorNotificationRepository notifications =
            mock(SubcontractorNotificationRepository.class);

    private final QuoteOutcomeLookup quoteOutcomeLookup =
            mock(QuoteOutcomeLookup.class);

    private SubcontractorWorkServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new SubcontractorWorkServiceImpl(
                subcontractorService,
                siteEvaluationService,
                notifications,
                Mappers.getMapper(SubcontractorWorkResponseMapper.class),
                new BusinessDay(
                        Clock.fixed(NOW, ZoneOffset.UTC),
                        "America/Toronto"
                ),
                Clock.fixed(NOW, ZoneOffset.UTC),
                Optional.of(quoteOutcomeLookup)
        );
    }

    private void givenAnActiveLinkedSubcontractor() {
        when(subcontractorService.getActiveLinkedSubcontractor(CLERK_USER_ID))
                .thenReturn(Mono.just(new Subcontractor(
                        SUBCONTRACTOR_ID,
                        "Camille Martin",
                        "camille@example.com",
                        "5145550100",
                        true,
                        CLERK_USER_ID,
                        InvitationStatus.SENT,
                        "inv_7"
                )));
    }

    private static AssignedSiteEvaluation assignedEvaluation(
            Instant appointment,
            SiteEvaluationStatus status,
            Instant completedAt
    ) {
        SiteEvaluation evaluation = new SiteEvaluation(
                5,
                42,
                SUBCONTRACTOR_ID,
                appointment,
                appointment.plus(Duration.ofHours(2)),
                appointment.minus(Duration.ofDays(2)),
                status,
                completedAt,
                null,
                null,
                null
        );

        return new AssignedSiteEvaluation(
                evaluation,
                TestData.entity("request-1")
        );
    }

    @Test
    void assignedWork_isTheSubcontractorsEvaluationsFromTheStartOfToday() {
        givenAnActiveLinkedSubcontractor();

        Instant tomorrow = NOW.plusSeconds(86_400);

        when(siteEvaluationService.getUpcomingEvaluations(
                SUBCONTRACTOR_ID,
                START_OF_TODAY_IN_MONTREAL
        )).thenReturn(Flux.just(
                assignedEvaluation(
                        tomorrow,
                        SiteEvaluationStatus.IN_PROGRESS,
                        null
                )
        ));

        StepVerifier.create(service.getAssignedWork(CLERK_USER_ID))
                .assertNext(work -> {
                    assertThat(work.type()).isEqualTo(WorkType.SITE_EVALUATION);
                    assertThat(work.id()).isEqualTo(5);
                    assertThat(work.clientPhone()).isEqualTo("5145551234");
                    assertThat(work.startsAt()).isEqualTo(tomorrow);
                })
                .verifyComplete();
    }

    @Test
    void completedWork_includesTheVisitContextAndOriginalCompletionTime() {
        givenAnActiveLinkedSubcontractor();

        Instant appointment = Instant.parse("2026-12-05T14:00:00Z");
        Instant completedAt = Instant.parse("2026-12-06T16:30:00Z");

        when(siteEvaluationService.getCompletedEvaluations(SUBCONTRACTOR_ID))
                .thenReturn(Flux.just(
                        assignedEvaluation(
                                appointment,
                                SiteEvaluationStatus.COMPLETED,
                                completedAt
                        )
                ));
        when(siteEvaluationService.getWindowMeasurements(5))
                .thenReturn(Flux.empty());
        when(quoteOutcomeLookup.findQuoteOutcome(5)).thenReturn(Mono.just(
                new QuoteOutcomeResponseDTO(
                        QuoteOutcomeStatus.SENT,
                        null,
                        null,
                        null,
                        null,
                        new QuoteOutcomeResponseDTO.SentQuote(
                                42,
                                completedAt,
                                completedAt.plusSeconds(86400)
                        )
                )));

        StepVerifier.create(service.getCompletedWork(CLERK_USER_ID))
                .assertNext(work -> {
                    assertThat(work.id()).isEqualTo(5);
                    assertThat(work.startsAt()).isEqualTo(appointment);
                    assertThat(work.status()).isEqualTo(SiteEvaluationStatus.COMPLETED);
                    assertThat(work.completedAt()).isEqualTo(completedAt);
                    assertThat(work.quoteStatus()).isEqualTo(QuoteOutcomeStatus.SENT);
                    assertThat(work.completedRecord()).isNull();
                })
                .verifyComplete();
    }

    @Test
    void oneEvaluation_isOnlyReturnedToItsCurrentAssignee() {
        givenAnActiveLinkedSubcontractor();

        Instant tomorrow = NOW.plusSeconds(86_400);

        when(siteEvaluationService.getAssignedEvaluation(5, SUBCONTRACTOR_ID))
                .thenReturn(Mono.just(
                        assignedEvaluation(
                                tomorrow,
                                SiteEvaluationStatus.IN_PROGRESS,
                                null
                        )
                ));

        when(siteEvaluationService.getAssignedEvaluation(6, SUBCONTRACTOR_ID))
                .thenReturn(Mono.empty());

        StepVerifier.create(service.getAssignedSiteEvaluation(CLERK_USER_ID, 5))
                .assertNext(work -> {
                    assertThat(work.id()).isEqualTo(5);
                    assertThat(work.quoteRequestId()).isEqualTo("request-1");
                    assertThat(work.status()).isEqualTo(SiteEvaluationStatus.IN_PROGRESS);
                })
                .verifyComplete();

        StepVerifier.create(service.getAssignedSiteEvaluation(CLERK_USER_ID, 6))
                .expectError(ResourceNotFoundException.class)
                .verify();
    }

    @ParameterizedTest
    @MethodSource("inconsistentQuoteOutcomes")
    void reopeningCompletedEvaluation_treatsInconsistentQuoteOutcomeAsUnknown(
            QuoteOutcomeStatus status,
            QuoteDetailsResponseDTO draftQuote
    ) {
        givenAnActiveLinkedSubcontractor();

        when(siteEvaluationService.getAssignedEvaluation(5, SUBCONTRACTOR_ID))
                .thenReturn(Mono.just(
                        assignedEvaluation(
                                NOW.minusSeconds(7200),
                                SiteEvaluationStatus.COMPLETED,
                                NOW
                        )
                ));

        when(siteEvaluationService.getWindowMeasurements(5))
                .thenReturn(Flux.empty());

        when(quoteOutcomeLookup.findQuoteOutcome(5))
                .thenReturn(Mono.just(
                        new QuoteOutcomeResponseDTO(status, draftQuote)
                ));

        StepVerifier.create(service.getAssignedSiteEvaluation(CLERK_USER_ID, 5))
                .assertNext(work -> {
                    assertThat(work.completedAt()).isEqualTo(NOW);
                    assertThat(work.completedRecord().quoteOutcome().status())
                            .isEqualTo(QuoteOutcomeStatus.UNKNOWN);
                    assertThat(work.completedRecord().quoteOutcome().draftQuote())
                            .isNull();
                })
                .verifyComplete();
    }

    private static Stream<Arguments> inconsistentQuoteOutcomes() {
        QuoteDetailsResponseDTO draft = mock(QuoteDetailsResponseDTO.class);
        when(draft.getStatus()).thenReturn("DRAFT");

        QuoteDetailsResponseDTO sent = mock(QuoteDetailsResponseDTO.class);
        when(sent.getStatus()).thenReturn("SENT");

        return Stream.of(
                Arguments.of(QuoteOutcomeStatus.DRAFT_READY, null),
                Arguments.of(QuoteOutcomeStatus.DRAFT_READY, sent),
                Arguments.of(QuoteOutcomeStatus.CALCULATION_FAILED, draft),
                Arguments.of(QuoteOutcomeStatus.UNKNOWN, draft),
                Arguments.of(null, null)
        );
    }

    @Test
    void anUnlinkedOrInactiveAccount_isRefused() {
        when(subcontractorService.getActiveLinkedSubcontractor(CLERK_USER_ID))
                .thenReturn(Mono.error(
                        new SubcontractorAccountLinkDeniedException()
                ));

        StepVerifier.create(service.getAssignedWork(CLERK_USER_ID))
                .expectError(SubcontractorAccountLinkDeniedException.class)
                .verify();

        StepVerifier.create(service.getCompletedWork(CLERK_USER_ID))
                .expectError(SubcontractorAccountLinkDeniedException.class)
                .verify();

        StepVerifier.create(service.getNotifications(CLERK_USER_ID))
                .expectError(SubcontractorAccountLinkDeniedException.class)
                .verify();

        verify(notifications, never()).findUnreadForSubcontractor(anyInt());
    }

    @Test
    void notifications_areTheUnreadOnesOfTheSubcontractor() {
        givenAnActiveLinkedSubcontractor();

        when(notifications.findUnreadForSubcontractor(SUBCONTRACTOR_ID))
                .thenReturn(Flux.just(
                        new SubcontractorNotificationView(
                                3,
                                "REASSIGNED",
                                5,
                                NOW,
                                null,
                                NOW,
                                "123 Rue Principale",
                                "Chambly",
                                "QC",
                                "J3L 1A1"
                        )
                ));

        StepVerifier.create(service.getNotifications(CLERK_USER_ID))
                .assertNext(notification -> {
                    assertThat(notification.kind()).isEqualTo(NotificationKind.REASSIGNED);
                    assertThat(notification.siteEvaluationId()).isEqualTo(5);
                    assertThat(notification.street()).isEqualTo("123 Rue Principale");
                })
                .verifyComplete();
    }

    @Test
    void dismissingANotification_marksItRead_orIsNotFound() {
        givenAnActiveLinkedSubcontractor();

        when(notifications.markRead(3, SUBCONTRACTOR_ID, NOW))
                .thenReturn(Mono.just(1));

        when(notifications.markRead(4, SUBCONTRACTOR_ID, NOW))
                .thenReturn(Mono.just(0));

        StepVerifier.create(service.dismissNotification(CLERK_USER_ID, 3))
                .verifyComplete();

        StepVerifier.create(service.dismissNotification(CLERK_USER_ID, 4))
                .expectError(ResourceNotFoundException.class)
                .verify();
    }
}