package com.mylvy.reflectoflow.BusinessLayer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.mylvy.reflectoflow.DataLayer.Subcontractor.InvitationStatus;
import com.mylvy.reflectoflow.DataLayer.Subcontractor.Subcontractor;
import com.mylvy.reflectoflow.DataLayer.Subcontractor.SubcontractorRepository;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequest;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequestRepository;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequestStatus;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.SiteEvaluation;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.ScheduledSiteEvaluation;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.SiteEvaluationRepository;
import com.mylvy.reflectoflow.DataLayer.subcontractorNotification.NotificationKind;
import com.mylvy.reflectoflow.DataLayer.subcontractorNotification.SubcontractorNotification;
import com.mylvy.reflectoflow.DataLayer.subcontractorNotification.SubcontractorNotificationRepository;
import com.mylvy.reflectoflow.Exceptions.Exceptions.QuoteRequestAlreadyHandledException;
import com.mylvy.reflectoflow.Exceptions.Exceptions.RequestValidationException;
import com.mylvy.reflectoflow.Exceptions.Exceptions.ResourceNotFoundException;
import com.mylvy.reflectoflow.Exceptions.Exceptions.SiteEvaluationNotChangeableException;
import com.mylvy.reflectoflow.Exceptions.Exceptions.SubcontractorNotAssignableException;
import com.mylvy.reflectoflow.Exceptions.Exceptions.SubcontractorUnavailableException;
import com.mylvy.reflectoflow.MappingLayer.SiteEvaluation.SiteEvaluationResponseMapper;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.SiteEvaluationRequestModel;
import com.mylvy.reflectoflow.TestData;
import com.mylvy.reflectoflow.configuration.BusinessDay;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.transaction.reactive.TransactionalOperator;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

class SiteEvaluationServiceUnitTest {

    private static final Instant NOW = Instant.parse("2026-12-08T14:00:00Z");
    private static final Instant TOMORROW_NINE = Instant.parse("2026-12-09T14:00:00Z");
    private static final long DURATION_MINUTES = 120;
    private static final String QUOTE_REQUEST_ID = "request-1";
    private static final int SUBCONTRACTOR_ID = 7;
    private static final int EVALUATION_ID = 5;
    private static final int OTHER_SUBCONTRACTOR_ID = 8;

    private final QuoteRequestRepository quoteRequests = mock(QuoteRequestRepository.class);
    private final SubcontractorRepository subcontractors = mock(SubcontractorRepository.class);
    private final SiteEvaluationRepository siteEvaluations = mock(SiteEvaluationRepository.class);
    private final SubcontractorNotificationRepository notifications = mock(SubcontractorNotificationRepository.class);
    private final TransactionalOperator transactions = mock(TransactionalOperator.class);

    private SiteEvaluationServiceImpl service;

    @BeforeEach
    void setUp() {
        when(transactions.transactional(any(Mono.class))).thenAnswer(call -> call.getArgument(0));
        service = new SiteEvaluationServiceImpl(quoteRequests, subcontractors, siteEvaluations, notifications,
                Mappers.getMapper(SiteEvaluationResponseMapper.class), transactions,
                Clock.fixed(NOW, ZoneOffset.UTC), new BusinessDay(Clock.fixed(NOW, ZoneOffset.UTC), "America/Toronto"),
                DURATION_MINUTES);
    }

    private static Subcontractor subcontractor(int id, String name, boolean active) {
        return new Subcontractor(id, name, name.toLowerCase().replace(' ', '.') + "@example.com", "5145550100",
                active, null, InvitationStatus.SENT, "inv_" + id);
    }

    private static QuoteRequest newRequest() {
        QuoteRequest request = TestData.entity(QUOTE_REQUEST_ID);
        request.setId(42);
        return request;
    }

    private static SiteEvaluationRequestModel body(Integer subcontractorId, Instant startsAt) {
        SiteEvaluationRequestModel body = new SiteEvaluationRequestModel();
        body.setSubcontractorId(subcontractorId);
        body.setStartsAt(startsAt);
        return body;
    }

    private void givenAnAvailableSubcontractor() {
        when(quoteRequests.findQuoteRequestByQuoteRequestId(QUOTE_REQUEST_ID)).thenReturn(Mono.just(newRequest()));
        when(subcontractors.findForUpdateById(SUBCONTRACTOR_ID))
                .thenReturn(Mono.just(subcontractor(SUBCONTRACTOR_ID, "Camille Martin", true)));
        when(siteEvaluations.existsBySubcontractorIdAndStartsAtBeforeAndEndsAtAfter(any(), any(), any()))
                .thenReturn(Mono.just(false));
        when(siteEvaluations.save(any(SiteEvaluation.class))).thenAnswer(call -> Mono.just(call.getArgument(0)));
        when(quoteRequests.save(any(QuoteRequest.class))).thenAnswer(call -> Mono.just(call.getArgument(0)));
    }

    @Test
    void assign_savesTheEvaluation_andTheRequestIsNoLongerNew() {
        givenAnAvailableSubcontractor();

        StepVerifier.create(service.assignSiteEvaluation(QUOTE_REQUEST_ID, body(SUBCONTRACTOR_ID, TOMORROW_NINE)))
                .assertNext(response -> {
                    assertThat(response.quoteRequestId()).isEqualTo(QUOTE_REQUEST_ID);
                    assertThat(response.quoteRequestStatus()).isEqualTo(QuoteRequestStatus.EVALUATION_SCHEDULED);
                    assertThat(response.subcontractorId()).isEqualTo(SUBCONTRACTOR_ID);
                    assertThat(response.subcontractorName()).isEqualTo("Camille Martin");
                    assertThat(response.startsAt()).isEqualTo(TOMORROW_NINE);
                    assertThat(response.endsAt()).isEqualTo(TOMORROW_NINE.plus(Duration.ofMinutes(DURATION_MINUTES)));
                })
                .verifyComplete();

        ArgumentCaptor<SiteEvaluation> saved = ArgumentCaptor.forClass(SiteEvaluation.class);
        verify(siteEvaluations).save(saved.capture());
        assertThat(saved.getValue().quoteRequestId()).isEqualTo(42);
        assertThat(saved.getValue().subcontractorId()).isEqualTo(SUBCONTRACTOR_ID);
        assertThat(saved.getValue().assignedAt()).isEqualTo(NOW);
        verify(siteEvaluations).existsBySubcontractorIdAndStartsAtBeforeAndEndsAtAfter(
                SUBCONTRACTOR_ID, TOMORROW_NINE.plus(Duration.ofMinutes(DURATION_MINUTES)), TOMORROW_NINE);
    }

    @Test
    void assign_inThePast_isRefused_withoutTouchingTheData() {
        StepVerifier.create(service.assignSiteEvaluation(QUOTE_REQUEST_ID, body(SUBCONTRACTOR_ID, NOW.minusSeconds(60))))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(RequestValidationException.class)
                        .extracting(e -> ((RequestValidationException) e).getMessageKeyByField())
                        .isEqualTo(Map.of("startsAt", "siteEvaluation.startsAt.past")))
                .verify();

        verify(quoteRequests, never()).findQuoteRequestByQuoteRequestId(any());
        verify(siteEvaluations, never()).save(any());
    }

    @Test
    void assign_rightNow_isRefused() {
        StepVerifier.create(service.assignSiteEvaluation(QUOTE_REQUEST_ID, body(SUBCONTRACTOR_ID, NOW)))
                .expectError(RequestValidationException.class)
                .verify();
    }

    @Test
    void assign_whenTheSubcontractorIsBooked_isRefused_andTheRequestStaysNew() {
        givenAnAvailableSubcontractor();
        when(siteEvaluations.existsBySubcontractorIdAndStartsAtBeforeAndEndsAtAfter(any(), any(), any()))
                .thenReturn(Mono.just(true));

        StepVerifier.create(service.assignSiteEvaluation(QUOTE_REQUEST_ID, body(SUBCONTRACTOR_ID, TOMORROW_NINE)))
                .expectError(SubcontractorUnavailableException.class)
                .verify();

        verify(siteEvaluations, never()).save(any());
        verify(quoteRequests, never()).save(any());
    }

    @Test
    void assign_aRequestThatIsNoLongerNew_isRefused() {
        QuoteRequest assigned = newRequest();
        assigned.setStatus(QuoteRequestStatus.EVALUATION_SCHEDULED);
        when(quoteRequests.findQuoteRequestByQuoteRequestId(QUOTE_REQUEST_ID)).thenReturn(Mono.just(assigned));

        StepVerifier.create(service.assignSiteEvaluation(QUOTE_REQUEST_ID, body(SUBCONTRACTOR_ID, TOMORROW_NINE)))
                .expectError(QuoteRequestAlreadyHandledException.class)
                .verify();

        verify(subcontractors, never()).findForUpdateById(SUBCONTRACTOR_ID);
    }

    @Test
    void assign_anUnknownRequest_isNotFound() {
        when(quoteRequests.findQuoteRequestByQuoteRequestId(QUOTE_REQUEST_ID)).thenReturn(Mono.empty());

        StepVerifier.create(service.assignSiteEvaluation(QUOTE_REQUEST_ID, body(SUBCONTRACTOR_ID, TOMORROW_NINE)))
                .expectError(ResourceNotFoundException.class)
                .verify();
    }

    @Test
    void assign_toAnUnknownSubcontractor_isRefused() {
        givenAnAvailableSubcontractor();
        when(subcontractors.findForUpdateById(SUBCONTRACTOR_ID)).thenReturn(Mono.empty());

        StepVerifier.create(service.assignSiteEvaluation(QUOTE_REQUEST_ID, body(SUBCONTRACTOR_ID, TOMORROW_NINE)))
                .expectError(SubcontractorNotAssignableException.class)
                .verify();
    }

    @Test
    void assign_toAnInactiveSubcontractor_isRefused() {
        givenAnAvailableSubcontractor();
        when(subcontractors.findForUpdateById(SUBCONTRACTOR_ID))
                .thenReturn(Mono.just(subcontractor(SUBCONTRACTOR_ID, "Camille Martin", false)));

        StepVerifier.create(service.assignSiteEvaluation(QUOTE_REQUEST_ID, body(SUBCONTRACTOR_ID, TOMORROW_NINE)))
                .expectError(SubcontractorNotAssignableException.class)
                .verify();

        verify(siteEvaluations, never()).save(any());
    }

    @Test
    void assign_whenAnotherAssignmentSavedTheRequestFirst_isRefused() {
        givenAnAvailableSubcontractor();
        when(siteEvaluations.save(any(SiteEvaluation.class))).thenReturn(Mono.error(new DuplicateKeyException("unique")));

        StepVerifier.create(service.assignSiteEvaluation(QUOTE_REQUEST_ID, body(SUBCONTRACTOR_ID, TOMORROW_NINE)))
                .expectError(QuoteRequestAlreadyHandledException.class)
                .verify();
    }

    @Test
    void assignableSubcontractors_keepTheOrderOfTheRepository_withOnlyTheIdAndName() {
        when(subcontractors.findActiveOrderByFullName()).thenReturn(Flux.just(
                subcontractor(3, "amélie Côté", true),
                subcontractor(1, "Zoé Roy", true)));

        StepVerifier.create(service.getAssignableSubcontractors())
                .assertNext(first -> {
                    assertThat(first.id()).isEqualTo(3);
                    assertThat(first.fullName()).isEqualTo("amélie Côté");
                })
                .assertNext(second -> assertThat(second.id()).isEqualTo(1))
                .verifyComplete();
    }

    private static SiteEvaluation scheduledEvaluation() {
        return new SiteEvaluation(EVALUATION_ID, 42, SUBCONTRACTOR_ID, TOMORROW_NINE,
                TOMORROW_NINE.plus(Duration.ofMinutes(DURATION_MINUTES)), NOW.minus(Duration.ofDays(1)));
    }

    private static QuoteRequest scheduledRequest() {
        QuoteRequest request = newRequest();
        request.setStatus(QuoteRequestStatus.EVALUATION_SCHEDULED);
        return request;
    }

    private void givenAChangeableEvaluation() {
        when(siteEvaluations.findForUpdateById(EVALUATION_ID)).thenReturn(Mono.just(scheduledEvaluation()));
        when(quoteRequests.findById(42)).thenReturn(Mono.just(scheduledRequest()));
        when(subcontractors.findForUpdateById(SUBCONTRACTOR_ID))
                .thenReturn(Mono.just(subcontractor(SUBCONTRACTOR_ID, "Camille Martin", true)));
        when(subcontractors.findForUpdateById(OTHER_SUBCONTRACTOR_ID))
                .thenReturn(Mono.just(subcontractor(OTHER_SUBCONTRACTOR_ID, "Jules Tremblay", true)));
        when(siteEvaluations.existsBySubcontractorIdAndStartsAtBeforeAndEndsAtAfterAndIdNot(any(), any(), any(), any()))
                .thenReturn(Mono.just(false));
        when(siteEvaluations.save(any(SiteEvaluation.class))).thenAnswer(call -> Mono.just(call.getArgument(0)));
        when(notifications.save(any(SubcontractorNotification.class))).thenAnswer(call -> Mono.just(call.getArgument(0)));
    }

    @Test
    void change_toAnotherTime_updatesTheEvaluation_andNotifiesTheSameSubcontractor() {
        givenAChangeableEvaluation();
        Instant later = TOMORROW_NINE.plus(Duration.ofDays(1));

        StepVerifier.create(service.changeSiteEvaluation(EVALUATION_ID, body(SUBCONTRACTOR_ID, later)))
                .assertNext(response -> {
                    assertThat(response.startsAt()).isEqualTo(later);
                    assertThat(response.endsAt()).isEqualTo(later.plus(Duration.ofMinutes(DURATION_MINUTES)));
                    assertThat(response.subcontractorId()).isEqualTo(SUBCONTRACTOR_ID);
                })
                .verifyComplete();

        ArgumentCaptor<SubcontractorNotification> sent = ArgumentCaptor.forClass(SubcontractorNotification.class);
        verify(notifications).save(sent.capture());
        assertThat(sent.getValue().kind()).isEqualTo(NotificationKind.RESCHEDULED);
        assertThat(sent.getValue().subcontractorId()).isEqualTo(SUBCONTRACTOR_ID);
        assertThat(sent.getValue().previousStartsAt()).isEqualTo(TOMORROW_NINE);
        assertThat(sent.getValue().newStartsAt()).isEqualTo(later);
        verify(siteEvaluations).existsBySubcontractorIdAndStartsAtBeforeAndEndsAtAfterAndIdNot(
                SUBCONTRACTOR_ID, later.plus(Duration.ofMinutes(DURATION_MINUTES)), later, EVALUATION_ID);
    }

    @Test
    void change_toAnotherSubcontractor_notifiesTheFormerOne() {
        givenAChangeableEvaluation();

        StepVerifier.create(service.changeSiteEvaluation(EVALUATION_ID, body(OTHER_SUBCONTRACTOR_ID, TOMORROW_NINE)))
                .assertNext(response -> assertThat(response.subcontractorName()).isEqualTo("Jules Tremblay"))
                .verifyComplete();

        ArgumentCaptor<SubcontractorNotification> sent = ArgumentCaptor.forClass(SubcontractorNotification.class);
        verify(notifications).save(sent.capture());
        assertThat(sent.getValue().kind()).isEqualTo(NotificationKind.REASSIGNED);
        assertThat(sent.getValue().subcontractorId()).isEqualTo(SUBCONTRACTOR_ID);
        assertThat(sent.getValue().newStartsAt()).isNull();
    }

    @Test
    void change_withNothingDifferent_sendsNoNotification() {
        givenAChangeableEvaluation();

        StepVerifier.create(service.changeSiteEvaluation(EVALUATION_ID, body(SUBCONTRACTOR_ID, TOMORROW_NINE)))
                .expectNextCount(1)
                .verifyComplete();

        verify(notifications, never()).save(any());
    }

    @Test
    void change_inThePast_isRefused_withoutTouchingTheData() {
        StepVerifier.create(service.changeSiteEvaluation(EVALUATION_ID, body(SUBCONTRACTOR_ID, NOW.minusSeconds(60))))
                .expectErrorSatisfies(error -> assertThat(((RequestValidationException) error).getMessageKeyByField())
                        .isEqualTo(Map.of("startsAt", "siteEvaluation.startsAt.past")))
                .verify();

        verify(siteEvaluations, never()).findForUpdateById(EVALUATION_ID);
    }

    @Test
    void change_toABookedSubcontractor_isRefused_andNothingIsSaved() {
        givenAChangeableEvaluation();
        when(siteEvaluations.existsBySubcontractorIdAndStartsAtBeforeAndEndsAtAfterAndIdNot(any(), any(), any(), any()))
                .thenReturn(Mono.just(true));

        StepVerifier.create(service.changeSiteEvaluation(EVALUATION_ID, body(OTHER_SUBCONTRACTOR_ID, TOMORROW_NINE)))
                .expectError(SubcontractorUnavailableException.class)
                .verify();

        verify(siteEvaluations, never()).save(any());
        verify(notifications, never()).save(any());
    }

    @Test
    void change_whenTheRequestIsNoLongerScheduled_isRefused() {
        givenAChangeableEvaluation();
        when(quoteRequests.findById(42)).thenReturn(Mono.just(newRequest()));

        StepVerifier.create(service.changeSiteEvaluation(EVALUATION_ID, body(SUBCONTRACTOR_ID, TOMORROW_NINE)))
                .expectError(SiteEvaluationNotChangeableException.class)
                .verify();
    }

    @Test
    void change_ofAnEvaluationThatAlreadyStarted_isRefused() {
        givenAChangeableEvaluation();
        when(siteEvaluations.findForUpdateById(EVALUATION_ID)).thenReturn(Mono.just(new SiteEvaluation(EVALUATION_ID, 42,
                SUBCONTRACTOR_ID, NOW.minusSeconds(60), NOW.plusSeconds(7_140), NOW.minus(Duration.ofDays(1)))));

        StepVerifier.create(service.changeSiteEvaluation(EVALUATION_ID, body(SUBCONTRACTOR_ID, TOMORROW_NINE)))
                .expectError(SiteEvaluationNotChangeableException.class)
                .verify();

        verify(siteEvaluations, never()).save(any());
    }

    @Test
    void change_anUnknownEvaluation_isNotFound() {
        when(siteEvaluations.findForUpdateById(EVALUATION_ID)).thenReturn(Mono.empty());

        StepVerifier.create(service.changeSiteEvaluation(EVALUATION_ID, body(SUBCONTRACTOR_ID, TOMORROW_NINE)))
                .expectError(ResourceNotFoundException.class)
                .verify();
    }

    @Test
    void scheduledEvaluations_startAtTheBeginningOfTodayInMontreal() {
        ScheduledSiteEvaluation scheduled = new ScheduledSiteEvaluation(EVALUATION_ID, QUOTE_REQUEST_ID, "Marie Tremblay",
                "5145551234", "123 Rue Principale", "Chambly", "QC", "J3L 1A1", SUBCONTRACTOR_ID, "Camille Martin",
                TOMORROW_NINE, TOMORROW_NINE.plus(Duration.ofMinutes(DURATION_MINUTES)));
        when(siteEvaluations.findScheduledSince("EVALUATION_SCHEDULED", Instant.parse("2026-12-08T05:00:00Z"))).thenReturn(Flux.just(scheduled));

        StepVerifier.create(service.getScheduledSiteEvaluations())
                .assertNext(model -> {
                    assertThat(model.id()).isEqualTo(EVALUATION_ID);
                    assertThat(model.clientName()).isEqualTo("Marie Tremblay");
                    assertThat(model.subcontractorName()).isEqualTo("Camille Martin");
                })
                .verifyComplete();
    }

    @Test
    void oneScheduledEvaluation_thatDoesNotExist_isNotFound() {
        when(siteEvaluations.findScheduledById("EVALUATION_SCHEDULED", EVALUATION_ID)).thenReturn(Mono.empty());

        StepVerifier.create(service.getScheduledSiteEvaluation(EVALUATION_ID))
                .expectError(ResourceNotFoundException.class)
                .verify();
    }
}
