package com.mylvy.reflectoflow.BusinessLayer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.mylvy.reflectoflow.DataLayer.Subcontractor.InvitationStatus;
import com.mylvy.reflectoflow.DataLayer.Subcontractor.Subcontractor;
import com.mylvy.reflectoflow.DataLayer.Subcontractor.SubcontractorRepository;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.AssignedSiteEvaluation;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.ScheduledSiteEvaluation;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.SiteEvaluationRepository;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.SiteEvaluationStatus;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.WindowMeasurementRepository;
import com.mylvy.reflectoflow.DataLayer.subcontractorNotification.NotificationKind;
import com.mylvy.reflectoflow.DataLayer.subcontractorNotification.SubcontractorNotificationRepository;
import com.mylvy.reflectoflow.DataLayer.subcontractorNotification.SubcontractorNotificationView;
import com.mylvy.reflectoflow.Exceptions.Exceptions.ResourceNotFoundException;
import com.mylvy.reflectoflow.Exceptions.Exceptions.SubcontractorAccountLinkDeniedException;
import com.mylvy.reflectoflow.MappingLayer.SubcontractorWork.SubcontractorWorkResponseMapper;
import com.mylvy.reflectoflow.PresentationLayer.SubcontractorWork.WorkType;
import com.mylvy.reflectoflow.configuration.BusinessDay;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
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
    private final WindowMeasurementRepository windows = mock(WindowMeasurementRepository.class);
    private final SubcontractorNotificationRepository notifications = mock(SubcontractorNotificationRepository.class);

    private SubcontractorWorkServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new SubcontractorWorkServiceImpl(subcontractors, siteEvaluations, windows, notifications,
                Mappers.getMapper(SubcontractorWorkResponseMapper.class),
                new BusinessDay(Clock.fixed(NOW, ZoneOffset.UTC), "America/Toronto"), Clock.fixed(NOW, ZoneOffset.UTC),
                Optional.empty());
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
                        tomorrow, tomorrow.plusSeconds(7_200), "IN_PROGRESS", null)));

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
        givenTheSubcontractorIs(true);
        Instant appointment = Instant.parse("2026-12-05T14:00:00Z");
        Instant completedAt = Instant.parse("2026-12-06T16:30:00Z");
        when(siteEvaluations.findCompletedForSubcontractor(SUBCONTRACTOR_ID)).thenReturn(Flux.just(
                new ScheduledSiteEvaluation(5, "request-1", "Marie Tremblay", "5145551234",
                        "123 Rue Principale", "Chambly", "QC", "J3L 1A1", SUBCONTRACTOR_ID, "Camille Martin",
                        appointment, appointment.plusSeconds(7_200), "COMPLETED", completedAt)));

        StepVerifier.create(service.getCompletedWork(CLERK_USER_ID))
                .assertNext(work -> {
                    assertThat(work.id()).isEqualTo(5);
                    assertThat(work.startsAt()).isEqualTo(appointment);
                    assertThat(work.status()).isEqualTo(SiteEvaluationStatus.COMPLETED);
                    assertThat(work.completedAt()).isEqualTo(completedAt);
                })
                .verifyComplete();
    }

    @Test
    void oneEvaluation_isOnlyReturnedToItsCurrentAssignee() {
        givenTheSubcontractorIs(true);
        Instant tomorrow = NOW.plusSeconds(86_400);
        when(siteEvaluations.findAssignedById(5, SUBCONTRACTOR_ID)).thenReturn(Mono.just(new AssignedSiteEvaluation(5,
                "request-1", "Marie Tremblay", "5145551234", "123 Rue Principale", "Chambly", "QC", "J3L 1A1",
                tomorrow, tomorrow.plusSeconds(7_200), SiteEvaluationStatus.IN_PROGRESS, null, null, null, null)));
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
}
