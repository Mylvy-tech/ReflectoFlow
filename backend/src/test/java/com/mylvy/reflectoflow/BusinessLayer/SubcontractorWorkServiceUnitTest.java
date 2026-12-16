package com.mylvy.reflectoflow.BusinessLayer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.mylvy.reflectoflow.DataLayer.quote.QuoteEntity;
import com.mylvy.reflectoflow.DataLayer.quote.QuoteRepository;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.*;
import com.mylvy.reflectoflow.DataLayer.Subcontractor.InvitationStatus;
import com.mylvy.reflectoflow.DataLayer.Subcontractor.Subcontractor;
import com.mylvy.reflectoflow.DataLayer.Subcontractor.SubcontractorRepository;
import com.mylvy.reflectoflow.DataLayer.subcontractorNotification.NotificationKind;
import com.mylvy.reflectoflow.DataLayer.subcontractorNotification.SubcontractorNotificationRepository;
import com.mylvy.reflectoflow.DataLayer.subcontractorNotification.SubcontractorNotificationView;
import com.mylvy.reflectoflow.Exceptions.Exceptions.ResourceNotFoundException;
import com.mylvy.reflectoflow.Exceptions.Exceptions.SubcontractorAccountLinkDeniedException;
import com.mylvy.reflectoflow.MappingLayer.SubcontractorWork.SubcontractorWorkResponseMapper;
import com.mylvy.reflectoflow.PresentationLayer.SubcontractorWork.WorkType;
import com.mylvy.reflectoflow.configuration.BusinessDay;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

class SubcontractorWorkServiceUnitTest {

    private static final Instant NOW = Instant.parse("2026-12-08T14:00:00Z");
    private static final Instant START_OF_TODAY_IN_MONTREAL = Instant.parse("2026-12-08T05:00:00Z");
    private static final String CLERK_USER_ID = "user_camille";
    private static final int SUBCONTRACTOR_ID = 7;

    private final SubcontractorRepository subcontractors = mock(SubcontractorRepository.class);
    private final SiteEvaluationRepository siteEvaluations = mock(SiteEvaluationRepository.class);
    private final SubcontractorNotificationRepository notifications = mock(SubcontractorNotificationRepository.class);

    private SubcontractorWorkServiceImpl service;

    private final QuoteRepository quotes = mock(QuoteRepository.class);
    private final WindowMeasurementRepository windowMeasurements =
            mock(WindowMeasurementRepository.class);
    @BeforeEach
    void setUp() {
        service = new SubcontractorWorkServiceImpl(
                subcontractors,
                siteEvaluations,
                notifications,
                Mappers.getMapper(SubcontractorWorkResponseMapper.class),
                new BusinessDay(
                        Clock.fixed(NOW, ZoneOffset.UTC),
                        "America/Toronto"
                ),
                Clock.fixed(NOW, ZoneOffset.UTC),
                quotes,
                windowMeasurements
        );
    }
    private void givenTheSubcontractorIs(boolean active) {
        when(subcontractors.findByClerkUserId(CLERK_USER_ID)).thenReturn(Mono.just(new Subcontractor(
                SUBCONTRACTOR_ID, "Camille Martin", "camille@example.com", "5145550100", active,
                CLERK_USER_ID, InvitationStatus.SENT, "inv_7")));
    }

    @Test
    void assignedWork_isTheSubcontractorsEvaluationsFromTheStartOfToday() {
        givenTheSubcontractorIs(true);
        Instant tomorrow = NOW.plusSeconds(86_400);
        when(siteEvaluations.findScheduledForSubcontractorSince("IN_PROGRESS", SUBCONTRACTOR_ID, START_OF_TODAY_IN_MONTREAL))
                .thenReturn(Flux.just(new ScheduledSiteEvaluation(5, "request-1", "Marie Tremblay", "5145551234",
                        "123 Rue Principale", "Chambly", "QC", "J3L 1A1", SUBCONTRACTOR_ID, "Camille Martin",
                        tomorrow, tomorrow.plusSeconds(7_200), "IN_PROGRESS")));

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
    void oneEvaluation_isOnlyReturnedToItsCurrentAssignee() {
        givenTheSubcontractorIs(true);
        Instant tomorrow = NOW.plusSeconds(86_400);
        when(siteEvaluations.findAssignedById(5, SUBCONTRACTOR_ID)).thenReturn(Mono.just(new ScheduledSiteEvaluation(5,
                "request-1", "Marie Tremblay", "5145551234", "123 Rue Principale", "Chambly", "QC", "J3L 1A1",
                SUBCONTRACTOR_ID, "Camille Martin", tomorrow, tomorrow.plusSeconds(7_200), "IN_PROGRESS")));
        when(siteEvaluations.findAssignedById(6, SUBCONTRACTOR_ID)).thenReturn(Mono.empty());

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

    @Test
    void anUnlinkedOrInactiveAccount_isRefused() {
        when(subcontractors.findByClerkUserId(CLERK_USER_ID)).thenReturn(Mono.empty());
        StepVerifier.create(service.getAssignedWork(CLERK_USER_ID))
                .expectError(SubcontractorAccountLinkDeniedException.class)
                .verify();

        givenTheSubcontractorIs(false);
        StepVerifier.create(service.getNotifications(CLERK_USER_ID))
                .expectError(SubcontractorAccountLinkDeniedException.class)
                .verify();
        verify(notifications, never()).findUnreadForSubcontractor(anyInt());
    }

    @Test
    void notifications_areTheUnreadOnesOfTheSubcontractor() {
        givenTheSubcontractorIs(true);
        when(notifications.findUnreadForSubcontractor(SUBCONTRACTOR_ID)).thenReturn(Flux.just(
                new SubcontractorNotificationView(3, "REASSIGNED", 5, NOW, null, NOW,
                        "123 Rue Principale", "Chambly", "QC", "J3L 1A1")));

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
        givenTheSubcontractorIs(true);
        when(notifications.markRead(3, SUBCONTRACTOR_ID, NOW)).thenReturn(Mono.just(1));
        when(notifications.markRead(4, SUBCONTRACTOR_ID, NOW)).thenReturn(Mono.just(0));

        StepVerifier.create(service.dismissNotification(CLERK_USER_ID, 3)).verifyComplete();
        StepVerifier.create(service.dismissNotification(CLERK_USER_ID, 4))
                .expectError(ResourceNotFoundException.class)
                .verify();
    }

    @Test
    void completedWork_withoutQuote_returnsEvaluationWithUnknownQuoteOutcome() {
        givenTheSubcontractorIs(true);

        stubCompletedEvaluation();

        when(quotes.findBySiteEvaluationId(5)).thenReturn(Mono.empty());

        StepVerifier.create(service.getCompletedWork(CLERK_USER_ID))
                .assertNext(work -> {
                    assertThat(work.id()).isEqualTo(5);
                    assertThat(work.completedRecord()).isNotNull();

                    assertThat(work.completedRecord().quoteOutcome().getStatus())
                            .isEqualTo(QuoteOutcomeStatus.UNKNOWN);

                    assertThat(work.completedRecord().quoteOutcome().getDraftQuote())
                            .isNull();
                })
                .verifyComplete();
    }

    @Test
    void completedWork_withNonDraftQuote_doesNotExposeQuoteDetails() {
        givenTheSubcontractorIs(true);

        stubCompletedEvaluation();

        QuoteEntity quote = new QuoteEntity(
                10,
                5,
                "SENT",
                new BigDecimal("500.00"),
                new BigDecimal("247.50"),
                new BigDecimal("747.50"),
                new BigDecimal("0.05"),
                new BigDecimal("37.38"),
                new BigDecimal("0.09975"),
                new BigDecimal("74.56"),
                new BigDecimal("859.44"),
                new BigDecimal("4.5"),
                new BigDecimal("55.00"),
                NOW
        );

        when(quotes.findBySiteEvaluationId(5)).thenReturn(Mono.just(quote));

        StepVerifier.create(service.getCompletedWork(CLERK_USER_ID))
                .assertNext(work -> {
                    assertThat(work.id()).isEqualTo(5);

                    assertThat(work.completedRecord().quoteOutcome().getStatus())
                            .isEqualTo(QuoteOutcomeStatus.UNKNOWN);

                    assertThat(work.completedRecord().quoteOutcome().getDraftQuote())
                            .isNull();
                })
                .verifyComplete();
    }

    private void stubCompletedEvaluation() {
        Instant completedAt = NOW.minusSeconds(3_600);

        ScheduledSiteEvaluation scheduled = new ScheduledSiteEvaluation(
                5,
                "request-1",
                "Marie Tremblay",
                "5145551234",
                "123 Rue Principale",
                "Chambly",
                "QC",
                "J3L 1A1",
                SUBCONTRACTOR_ID,
                "Camille Martin",
                NOW.minusSeconds(7_200),
                completedAt,
                "COMPLETED"
        );

        SiteEvaluation evaluation = new SiteEvaluation(
                5,
                1,
                SUBCONTRACTOR_ID,
                NOW.minusSeconds(7_200),
                completedAt,
                NOW.minusSeconds(86_400),
                SiteEvaluationStatus.COMPLETED,
                completedAt,
                "MEDIUM",
                new BigDecimal("4.5"),
                "Installation completed successfully"
        );

        when(siteEvaluations.findCompletedForSubcontractor(SUBCONTRACTOR_ID))
                .thenReturn(Flux.just(scheduled));

        when(siteEvaluations.findById(5))
                .thenReturn(Mono.just(evaluation));

        when(windowMeasurements.findAllBySiteEvaluationIdOrderById(5))
                .thenReturn(Flux.empty());
    }
}
