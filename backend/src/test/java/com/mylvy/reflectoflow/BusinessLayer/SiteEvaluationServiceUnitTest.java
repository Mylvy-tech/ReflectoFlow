package com.mylvy.reflectoflow.BusinessLayer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.mylvy.reflectoflow.DataLayer.Subcontractor.InvitationStatus;
import com.mylvy.reflectoflow.DataLayer.Subcontractor.Subcontractor;
import com.mylvy.reflectoflow.DataLayer.Subcontractor.SubcontractorRepository;
import com.mylvy.reflectoflow.DataLayer.quote.QuoteCalculationFailure;
import com.mylvy.reflectoflow.DataLayer.quote.QuoteCalculationFailureRepository;
import com.mylvy.reflectoflow.DataLayer.quote.QuoteCalculationFailureWriter;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequest;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequestRepository;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequestStatus;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.AssignedSiteEvaluation;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.QuoteFilmType;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.SiteEvaluation;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.SiteEvaluationRepository;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.SiteEvaluationStatus;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.WindowMeasurement;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.WindowMeasurementRepository;
import com.mylvy.reflectoflow.DataLayer.subcontractorNotification.NotificationKind;
import com.mylvy.reflectoflow.DataLayer.subcontractorNotification.SubcontractorNotification;
import com.mylvy.reflectoflow.DataLayer.subcontractorNotification.SubcontractorNotificationRepository;
import com.mylvy.reflectoflow.Exceptions.Exceptions.QuoteCalculationException;
import com.mylvy.reflectoflow.Exceptions.Exceptions.QuoteRequestAlreadyHandledException;
import com.mylvy.reflectoflow.Exceptions.Exceptions.RequestValidationException;
import com.mylvy.reflectoflow.Exceptions.Exceptions.ResourceNotFoundException;
import com.mylvy.reflectoflow.Exceptions.Exceptions.SiteEvaluationNotChangeableException;
import com.mylvy.reflectoflow.Exceptions.Exceptions.SubcontractorNotAssignableException;
import com.mylvy.reflectoflow.Exceptions.Exceptions.SubcontractorUnavailableException;
import com.mylvy.reflectoflow.MappingLayer.SiteEvaluation.SiteEvaluationResponseMapper;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.QuoteSummaryResponseDTO;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.SiteEvaluationRequestModel;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.SiteEvaluationSubmissionRequest;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.SubmissionOutcome;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.WindowMeasurementRequestDto;
import com.mylvy.reflectoflow.TestData;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.domain.Sort;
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
    private static final String CLERK_SUBJECT = "assigned-subcontractor";

    private final SiteEvaluationEmailService emails =
            mock(SiteEvaluationEmailService.class, call -> Mono.empty());
    private final QuoteRequestRepository quoteRequests = mock(QuoteRequestRepository.class);
    private final SubcontractorRepository subcontractors = mock(SubcontractorRepository.class);
    private final SiteEvaluationRepository siteEvaluations = mock(SiteEvaluationRepository.class);
    private final WindowMeasurementRepository windows = mock(WindowMeasurementRepository.class);
    private final SubcontractorNotificationRepository notifications =
            mock(SubcontractorNotificationRepository.class);
    private final TransactionalOperator transactions = mock(TransactionalOperator.class);
    private final QuoteRequestService quoteRequestService = mock(QuoteRequestService.class);
    private final SubcontractorService subcontractorService = mock(SubcontractorService.class);
    private final QuoteService quoteService = mock(QuoteService.class);
    private final QuoteCalculationFailureRepository quoteCalculationFailures =
            mock(QuoteCalculationFailureRepository.class);
    private final QuoteCalculationFailureWriter quoteCalculationFailureWriter =
            mock(QuoteCalculationFailureWriter.class);

    private final SiteEvaluationResponseMapper responseMapper =
            Mappers.getMapper(SiteEvaluationResponseMapper.class);
    private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);

    private SiteEvaluationServiceImpl service;

    @BeforeEach
    void setUp() {
        when(transactions.transactional(any(Mono.class)))
                .thenAnswer(call -> call.getArgument(0));

        service = new SiteEvaluationServiceImpl(
                emails,
                quoteRequests,
                subcontractors,
                siteEvaluations,
                windows,
                notifications,
                responseMapper,
                transactions,
                clock,
                DURATION_MINUTES,
                quoteRequestService,
                subcontractorService,
                quoteService,
                quoteCalculationFailureWriter,

                quoteCalculationFailures
        );
    }

    // -------------------------------------------------------------------------
    // Lookups
    // -------------------------------------------------------------------------

    @Test
    void assignedEvaluationReturnsSavedDetailsForTheCurrentAssignee() {
        SiteEvaluation evaluation = completedEvaluation();
        QuoteRequest quoteRequest = scheduledRequest();

        when(quoteRequestService.findQuoteRequest(evaluation.quoteRequestId()))
                .thenReturn(Mono.just(quoteRequest));
        when(siteEvaluations.findByIdAndSubcontractorId(EVALUATION_ID, SUBCONTRACTOR_ID))
                .thenReturn(Mono.just(evaluation));
        when(siteEvaluations.findByIdAndSubcontractorId(EVALUATION_ID, OTHER_SUBCONTRACTOR_ID))
                .thenReturn(Mono.empty());

        StepVerifier.create(service.getAssignedEvaluation(EVALUATION_ID, SUBCONTRACTOR_ID))
                .expectNext(new AssignedSiteEvaluation(evaluation, quoteRequest))
                .verifyComplete();

        StepVerifier.create(service.getAssignedEvaluation(EVALUATION_ID, OTHER_SUBCONTRACTOR_ID))
                .verifyComplete();
    }

    @Test
    void completedEvaluationsReturnTheAssigneesSavedVisits() {
        SiteEvaluation evaluation = completedEvaluation();
        QuoteRequest quoteRequest = scheduledRequest();

        when(quoteRequestService.findQuoteRequests(List.of(evaluation.quoteRequestId())))
                .thenReturn(Flux.just(quoteRequest));
        when(siteEvaluations.findAllBySubcontractorIdAndStatus(
                eq(SUBCONTRACTOR_ID),
                eq(SiteEvaluationStatus.COMPLETED),
                any(Sort.class)))
                .thenReturn(Flux.just(evaluation));

        StepVerifier.create(service.getCompletedEvaluations(SUBCONTRACTOR_ID))
                .expectNext(new AssignedSiteEvaluation(evaluation, quoteRequest))
                .verifyComplete();
    }

    @Test
    void upcomingEvaluationsReturnTheAssigneesVisitsWithTheRequestContext() {
        SiteEvaluation evaluation = scheduledEvaluation();
        QuoteRequest quoteRequest = scheduledRequest();

        when(quoteRequestService.findQuoteRequests(List.of(evaluation.quoteRequestId())))
                .thenReturn(Flux.just(quoteRequest));
        when(siteEvaluations.findAllBySubcontractorIdAndStatusAndStartsAtGreaterThanEqual(
                eq(SUBCONTRACTOR_ID),
                eq(SiteEvaluationStatus.IN_PROGRESS),
                eq(NOW),
                any(Sort.class)))
                .thenReturn(Flux.just(evaluation));

        StepVerifier.create(service.getUpcomingEvaluations(SUBCONTRACTOR_ID, NOW))
                .expectNext(new AssignedSiteEvaluation(evaluation, quoteRequest))
                .verifyComplete();
    }

    @Test
    void getWindowMeasurementsReturnsSavedMeasurementsForTheEvaluation() {
        WindowMeasurement lobby = new WindowMeasurement(
                12, EVALUATION_ID, "Front lobby",
                new BigDecimal("120"), new BigDecimal("118"),
                2, "Tempered glass", QuoteFilmType.PRIVACY,
                new BigDecimal("2.83"), "m²"
        );
        WindowMeasurement office = new WindowMeasurement(
                13, EVALUATION_ID, "Office",
                new BigDecimal("90"), new BigDecimal("110"),
                1, null, QuoteFilmType.SOLAR, null, null
        );

        when(windows.findAllBySiteEvaluationIdOrderById(EVALUATION_ID))
                .thenReturn(Flux.just(lobby, office));

        StepVerifier.create(service.getWindowMeasurements(EVALUATION_ID))
                .expectNext(lobby, office)
                .verifyComplete();
    }

    // -------------------------------------------------------------------------
    // Submission + quote calculation
    // Public method: submitSiteEvaluation(int id, String clerkSubject, request)
    // -------------------------------------------------------------------------

    @Test
    void submissionDoesNotStartQuoteCalculationWhenSavingMeasurementsFails() {
        int evaluationId = 42;

        SiteEvaluation evaluation = new SiteEvaluation(
                evaluationId, 1, SUBCONTRACTOR_ID,
                TOMORROW_NINE, TOMORROW_NINE.plusSeconds(3600),
                NOW, SiteEvaluationStatus.IN_PROGRESS,
                null, null, null, null
        );

        when(subcontractorService.getActiveLinkedSubcontractor(CLERK_SUBJECT))
                .thenReturn(Mono.just(subcontractor(SUBCONTRACTOR_ID, "Camille Martin", true)));
        when(siteEvaluations.findForUpdateById(evaluationId))
                .thenReturn(Mono.just(evaluation));
        when(siteEvaluations.save(any(SiteEvaluation.class)))
                .thenAnswer(call -> Mono.just(call.getArgument(0)));
        when(windows.deleteBySiteEvaluationId(evaluationId))
                .thenReturn(Mono.empty());

        IllegalStateException saveFailure =
                new IllegalStateException("Measurements could not be saved");

        when(windows.saveAll(anyList()))
                .thenReturn(Flux.error(saveFailure));

        StepVerifier.create(service.submitSiteEvaluation(
                        evaluationId, CLERK_SUBJECT, validSubmissionRequest()))
                .expectErrorMatches(error -> error == saveFailure)
                .verify();

        verifyNoInteractions(quoteService);
    }

    @Test
    void submissionPersistsMissingFilmPriceFailureWithTheFilmType() {
        submitEvaluationWithQuoteFailure(
                new QuoteCalculationException(
                        "MISSING_FILM_PRICE", "PRIVACY",
                        "No configured price for film type: PRIVACY"),
                "MISSING_FILM_PRICE",
                "PRIVACY",
                "No configured price for film type: PRIVACY"
        );
    }

    @Test
    void submissionPersistsMissingLabourRateFailure() {
        submitEvaluationWithQuoteFailure(
                new QuoteCalculationException(
                        "MISSING_LABOUR_RATE", null,
                        "No labour rate is configured."),
                "MISSING_LABOUR_RATE",
                null,
                "No labour rate is configured."
        );
    }

    @Test
    void submissionPersistsGenericQuoteCalculationFailure() {
        submitEvaluationWithQuoteFailure(
                new RuntimeException("Unexpected calculation error"),
                "QUOTE_CALCULATION_FAILED",
                null,
                "The quote could not be calculated. Please review the evaluation and pricing configuration."
        );
    }

    @Test
    void submissionStillReturnsFailureWhenFailureCannotBePersisted() {
        prepareValidSubmission();

        when(quoteService.calculateQuote(EVALUATION_ID))
                .thenReturn(Mono.error(new RuntimeException("Calculation error")));

        when(quoteCalculationFailureWriter.save(any(QuoteCalculationFailure.class)))
                .thenReturn(Mono.error(new RuntimeException("Database error")));

        StepVerifier.create(service.submitSiteEvaluation(
                        EVALUATION_ID, CLERK_SUBJECT, validSubmissionRequest()))
                .assertNext(response ->
                        assertThat(response.outcome())
                                .isEqualTo(SubmissionOutcome.SAVED_QUOTE_FAILED))
                .verifyComplete();
    }

    @Test
    void submissionReturnsQuoteReadyAndClearsPreviousFailureWhenCalculationSucceeds() {
        prepareValidSubmission();

        QuoteSummaryResponseDTO quote = new QuoteSummaryResponseDTO(
                1,
                new BigDecimal("250.00"),
                "DRAFT"
        );

        when(quoteService.calculateQuote(EVALUATION_ID))
                .thenReturn(Mono.just(quote));

        when(quoteCalculationFailures.deleteById(EVALUATION_ID))
                .thenReturn(Mono.empty());

        StepVerifier.create(service.submitSiteEvaluation(
                        EVALUATION_ID, CLERK_SUBJECT, validSubmissionRequest()))
                .assertNext(response -> {
                    assertThat(response.outcome())
                            .isEqualTo(SubmissionOutcome.SAVED_QUOTE_READY);
                    assertThat(response.draftQuote().totalAmount())
                            .isEqualByComparingTo("250.00");
                })
                .verifyComplete();

        verify(quoteCalculationFailures).deleteById(EVALUATION_ID);
        verifyNoInteractions(quoteCalculationFailureWriter);
    }

    // -------------------------------------------------------------------------
    // Assign
    // -------------------------------------------------------------------------

    @Test
    void assign_savesTheEvaluation_andTheRequestIsNoLongerNew() {
        givenAnAvailableSubcontractor();

        StepVerifier.create(service.assignSiteEvaluation(
                        QUOTE_REQUEST_ID, body(SUBCONTRACTOR_ID, TOMORROW_NINE)))
                .assertNext(response -> {
                    assertThat(response.quoteRequestId()).isEqualTo(QUOTE_REQUEST_ID);
                    assertThat(response.quoteRequestStatus())
                            .isEqualTo(QuoteRequestStatus.EVALUATION_SCHEDULED);
                    assertThat(response.subcontractorId()).isEqualTo(SUBCONTRACTOR_ID);
                    assertThat(response.subcontractorName()).isEqualTo("Camille Martin");
                    assertThat(response.startsAt()).isEqualTo(TOMORROW_NINE);
                    assertThat(response.endsAt())
                            .isEqualTo(TOMORROW_NINE.plus(Duration.ofMinutes(DURATION_MINUTES)));
                })
                .verifyComplete();

        ArgumentCaptor<SiteEvaluation> saved = ArgumentCaptor.forClass(SiteEvaluation.class);
        verify(siteEvaluations).save(saved.capture());

        assertThat(saved.getValue().quoteRequestId()).isEqualTo(42);
        assertThat(saved.getValue().subcontractorId()).isEqualTo(SUBCONTRACTOR_ID);
        assertThat(saved.getValue().assignedAt()).isEqualTo(NOW);

        verify(siteEvaluations).existsBySubcontractorIdAndStartsAtBeforeAndEndsAtAfter(
                SUBCONTRACTOR_ID,
                TOMORROW_NINE.plus(Duration.ofMinutes(DURATION_MINUTES)),
                TOMORROW_NINE
        );

        ArgumentCaptor<Subcontractor> emailed = ArgumentCaptor.forClass(Subcontractor.class);
        verify(emails).sendAssignment(emailed.capture(), any(), any(), any());
        assertThat(emailed.getValue().id()).isEqualTo(SUBCONTRACTOR_ID);
    }

    @Test
    void assign_inThePast_isRefused_withoutTouchingTheData() {
        StepVerifier.create(service.assignSiteEvaluation(
                        QUOTE_REQUEST_ID, body(SUBCONTRACTOR_ID, NOW.minusSeconds(60))))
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
        StepVerifier.create(service.assignSiteEvaluation(
                        QUOTE_REQUEST_ID, body(SUBCONTRACTOR_ID, NOW)))
                .expectError(RequestValidationException.class)
                .verify();
    }

    @Test
    void assign_whenTheSubcontractorIsBooked_isRefused_andTheRequestStaysNew() {
        givenAnAvailableSubcontractor();

        when(siteEvaluations.existsBySubcontractorIdAndStartsAtBeforeAndEndsAtAfter(any(), any(), any()))
                .thenReturn(Mono.just(true));

        StepVerifier.create(service.assignSiteEvaluation(
                        QUOTE_REQUEST_ID, body(SUBCONTRACTOR_ID, TOMORROW_NINE)))
                .expectError(SubcontractorUnavailableException.class)
                .verify();

        verify(siteEvaluations, never()).save(any());
        verify(quoteRequests, never()).save(any());
        verify(emails, never()).sendAssignment(any(), any(), any(), any());
    }

    @Test
    void assign_aRequestThatIsNoLongerNew_isRefused() {
        QuoteRequest assigned = newRequest();
        assigned.setStatus(QuoteRequestStatus.EVALUATION_SCHEDULED);

        when(quoteRequests.findQuoteRequestByQuoteRequestId(QUOTE_REQUEST_ID))
                .thenReturn(Mono.just(assigned));

        StepVerifier.create(service.assignSiteEvaluation(
                        QUOTE_REQUEST_ID, body(SUBCONTRACTOR_ID, TOMORROW_NINE)))
                .expectError(QuoteRequestAlreadyHandledException.class)
                .verify();

        verify(subcontractors, never()).findForUpdateById(SUBCONTRACTOR_ID);
    }

    @Test
    void assign_anUnknownRequest_isNotFound() {
        when(quoteRequests.findQuoteRequestByQuoteRequestId(QUOTE_REQUEST_ID))
                .thenReturn(Mono.empty());

        StepVerifier.create(service.assignSiteEvaluation(
                        QUOTE_REQUEST_ID, body(SUBCONTRACTOR_ID, TOMORROW_NINE)))
                .expectError(ResourceNotFoundException.class)
                .verify();
    }

    @Test
    void assign_toAnUnknownSubcontractor_isRefused() {
        givenAnAvailableSubcontractor();

        when(subcontractors.findForUpdateById(SUBCONTRACTOR_ID))
                .thenReturn(Mono.empty());

        StepVerifier.create(service.assignSiteEvaluation(
                        QUOTE_REQUEST_ID, body(SUBCONTRACTOR_ID, TOMORROW_NINE)))
                .expectError(SubcontractorNotAssignableException.class)
                .verify();
    }

    @Test
    void assign_toAnInactiveSubcontractor_isRefused() {
        givenAnAvailableSubcontractor();

        when(subcontractors.findForUpdateById(SUBCONTRACTOR_ID))
                .thenReturn(Mono.just(subcontractor(SUBCONTRACTOR_ID, "Camille Martin", false)));

        StepVerifier.create(service.assignSiteEvaluation(
                        QUOTE_REQUEST_ID, body(SUBCONTRACTOR_ID, TOMORROW_NINE)))
                .expectError(SubcontractorNotAssignableException.class)
                .verify();

        verify(siteEvaluations, never()).save(any());
    }

    @Test
    void assign_whenAnotherAssignmentSavedTheRequestFirst_isRefused() {
        givenAnAvailableSubcontractor();

        when(siteEvaluations.save(any(SiteEvaluation.class)))
                .thenReturn(Mono.error(new DuplicateKeyException("unique")));

        StepVerifier.create(service.assignSiteEvaluation(
                        QUOTE_REQUEST_ID, body(SUBCONTRACTOR_ID, TOMORROW_NINE)))
                .expectError(QuoteRequestAlreadyHandledException.class)
                .verify();
    }

    @Test
    void assignableSubcontractors_keepTheOrderOfTheRepository_withOnlyTheIdAndName() {
        when(subcontractors.findLinkedActiveOrderByFullName())
                .thenReturn(Flux.just(
                        subcontractor(3, "amélie Côté", true),
                        subcontractor(1, "Zoé Roy", true)
                ));

        StepVerifier.create(service.getAssignableSubcontractors())
                .assertNext(first -> {
                    assertThat(first.id()).isEqualTo(3);
                    assertThat(first.fullName()).isEqualTo("amélie Côté");
                })
                .assertNext(second -> assertThat(second.id()).isEqualTo(1))
                .verifyComplete();
    }

    // -------------------------------------------------------------------------
    // Change evaluation
    // -------------------------------------------------------------------------

    @Test
    void change_toAnotherTime_updatesTheEvaluation_andNotifiesTheSameSubcontractor() {
        givenAChangeableEvaluation();
        Instant later = TOMORROW_NINE.plus(Duration.ofDays(1));

        StepVerifier.create(service.changeSiteEvaluation(
                        EVALUATION_ID, body(SUBCONTRACTOR_ID, later)))
                .assertNext(response -> {
                    assertThat(response.startsAt()).isEqualTo(later);
                    assertThat(response.endsAt())
                            .isEqualTo(later.plus(Duration.ofMinutes(DURATION_MINUTES)));
                    assertThat(response.subcontractorId()).isEqualTo(SUBCONTRACTOR_ID);
                })
                .verifyComplete();

        ArgumentCaptor<SubcontractorNotification> sent =
                ArgumentCaptor.forClass(SubcontractorNotification.class);
        verify(notifications).save(sent.capture());

        assertThat(sent.getValue().kind()).isEqualTo(NotificationKind.RESCHEDULED);
        assertThat(sent.getValue().subcontractorId()).isEqualTo(SUBCONTRACTOR_ID);
        assertThat(sent.getValue().previousStartsAt()).isEqualTo(TOMORROW_NINE);
        assertThat(sent.getValue().newStartsAt()).isEqualTo(later);

        verify(siteEvaluations).existsBySubcontractorIdAndStartsAtBeforeAndEndsAtAfterAndIdNot(
                SUBCONTRACTOR_ID,
                later.plus(Duration.ofMinutes(DURATION_MINUTES)),
                later,
                EVALUATION_ID
        );

        verify(emails, never()).sendAssignment(any(), any(), any(), any());
    }

    @Test
    void change_toAnotherSubcontractor_notifiesTheFormerOne() {
        givenAChangeableEvaluation();

        StepVerifier.create(service.changeSiteEvaluation(
                        EVALUATION_ID, body(OTHER_SUBCONTRACTOR_ID, TOMORROW_NINE)))
                .assertNext(response -> assertThat(response.subcontractorName()).isEqualTo("Jules Tremblay"))
                .verifyComplete();

        ArgumentCaptor<SubcontractorNotification> sent =
                ArgumentCaptor.forClass(SubcontractorNotification.class);
        verify(notifications).save(sent.capture());

        assertThat(sent.getValue().kind()).isEqualTo(NotificationKind.REASSIGNED);
        assertThat(sent.getValue().subcontractorId()).isEqualTo(SUBCONTRACTOR_ID);
        assertThat(sent.getValue().newStartsAt()).isNull();

        ArgumentCaptor<Subcontractor> emailed = ArgumentCaptor.forClass(Subcontractor.class);
        verify(emails).sendAssignment(emailed.capture(), any(), any(), any());
        assertThat(emailed.getValue().id()).isEqualTo(OTHER_SUBCONTRACTOR_ID);
    }

    @Test
    void change_withNothingDifferent_sendsNoNotification() {
        givenAChangeableEvaluation();

        StepVerifier.create(service.changeSiteEvaluation(
                        EVALUATION_ID, body(SUBCONTRACTOR_ID, TOMORROW_NINE)))
                .expectNextCount(1)
                .verifyComplete();

        verify(notifications, never()).save(any());
    }

    @Test
    void change_toANewTimeInThePast_isRefused_withoutTouchingTheData() {
        givenAChangeableEvaluation();

        StepVerifier.create(service.changeSiteEvaluation(
                        EVALUATION_ID, body(SUBCONTRACTOR_ID, NOW.minusSeconds(60))))
                .expectErrorSatisfies(error -> assertThat(
                        ((RequestValidationException) error).getMessageKeyByField())
                        .isEqualTo(Map.of("startsAt", "siteEvaluation.startsAt.past")))
                .verify();

        verify(siteEvaluations, never()).save(any());
    }

    @Test
    void change_toABookedSubcontractor_isRefused_andNothingIsSaved() {
        givenAChangeableEvaluation();

        when(siteEvaluations.existsBySubcontractorIdAndStartsAtBeforeAndEndsAtAfterAndIdNot(
                any(), any(), any(), any()))
                .thenReturn(Mono.just(true));

        StepVerifier.create(service.changeSiteEvaluation(
                        EVALUATION_ID, body(OTHER_SUBCONTRACTOR_ID, TOMORROW_NINE)))
                .expectError(SubcontractorUnavailableException.class)
                .verify();

        verify(siteEvaluations, never()).save(any());
        verify(notifications, never()).save(any());
    }

    @Test
    void change_ofACompletedEvaluation_isRefused() {
        givenAChangeableEvaluation();

        when(siteEvaluations.findForUpdateById(EVALUATION_ID))
                .thenReturn(Mono.just(evaluationAt(
                        TOMORROW_NINE, SiteEvaluationStatus.COMPLETED)));

        StepVerifier.create(service.changeSiteEvaluation(
                        EVALUATION_ID, body(SUBCONTRACTOR_ID, TOMORROW_NINE.plusSeconds(3_600))))
                .expectError(SiteEvaluationNotChangeableException.class)
                .verify();

        verify(siteEvaluations, never()).save(any());
    }

    @Test
    void change_ofAMissedVisit_toAFutureSlot_isAccepted() {
        givenAChangeableEvaluation();

        when(siteEvaluations.findForUpdateById(EVALUATION_ID))
                .thenReturn(Mono.just(evaluationAt(
                        NOW.minus(Duration.ofDays(1)), SiteEvaluationStatus.IN_PROGRESS)));

        StepVerifier.create(service.changeSiteEvaluation(
                        EVALUATION_ID, body(SUBCONTRACTOR_ID, TOMORROW_NINE)))
                .assertNext(response -> assertThat(response.startsAt()).isEqualTo(TOMORROW_NINE))
                .verifyComplete();
    }

    @Test
    void change_ofTheSubcontractorOnly_keepsTheExactUpcomingAppointment() {
        givenAChangeableEvaluation();

        Instant upcoming = TOMORROW_NINE.plusSeconds(17);
        SiteEvaluation current = new SiteEvaluation(
                EVALUATION_ID, 42, SUBCONTRACTOR_ID,
                upcoming, upcoming.plus(Duration.ofMinutes(90)),
                NOW.minus(Duration.ofDays(3)), SiteEvaluationStatus.IN_PROGRESS,
                null, "Ladder", new BigDecimal("2.50"), "Use the side door."
        );

        when(siteEvaluations.findForUpdateById(EVALUATION_ID))
                .thenReturn(Mono.just(current));

        StepVerifier.create(service.changeSiteEvaluation(
                        EVALUATION_ID, body(OTHER_SUBCONTRACTOR_ID, upcoming)))
                .assertNext(response -> {
                    assertThat(response.subcontractorId()).isEqualTo(OTHER_SUBCONTRACTOR_ID);
                    assertThat(response.startsAt()).isEqualTo(upcoming);
                    assertThat(response.endsAt()).isEqualTo(current.endsAt());
                })
                .verifyComplete();

        verify(siteEvaluations).save(new SiteEvaluation(
                EVALUATION_ID, 42, OTHER_SUBCONTRACTOR_ID,
                upcoming, current.endsAt(), current.assignedAt(),
                SiteEvaluationStatus.IN_PROGRESS, null,
                "Ladder", new BigDecimal("2.50"), "Use the side door."
        ));
    }

    @Test
    void change_ofTheSubcontractorOnly_onAMissedVisit_asksForANewSlot() {
        givenAChangeableEvaluation();

        Instant missed = NOW.minus(Duration.ofDays(1));

        when(siteEvaluations.findForUpdateById(EVALUATION_ID))
                .thenReturn(Mono.just(evaluationAt(missed, SiteEvaluationStatus.IN_PROGRESS)));

        StepVerifier.create(service.changeSiteEvaluation(
                        EVALUATION_ID, body(OTHER_SUBCONTRACTOR_ID, missed)))
                .expectErrorSatisfies(error -> assertThat(
                        ((RequestValidationException) error).getMessageKeyByField())
                        .isEqualTo(Map.of("startsAt", "siteEvaluation.startsAt.past")))
                .verify();

        verify(siteEvaluations, never()).save(any());
    }

    @Test
    void change_toASubcontractorWithoutALinkedAccount_isRefused() {
        givenAChangeableEvaluation();

        when(subcontractors.findForUpdateById(OTHER_SUBCONTRACTOR_ID))
                .thenReturn(Mono.just(new Subcontractor(
                        OTHER_SUBCONTRACTOR_ID,
                        "Jules Tremblay",
                        "jules@example.com",
                        "5145550100",
                        true,
                        null,
                        InvitationStatus.SENT,
                        "inv_8"
                )));

        StepVerifier.create(service.changeSiteEvaluation(
                        EVALUATION_ID, body(OTHER_SUBCONTRACTOR_ID, TOMORROW_NINE)))
                .expectError(SubcontractorNotAssignableException.class)
                .verify();
    }

    @Test
    void change_anUnknownEvaluation_isNotFound() {
        when(siteEvaluations.findForUpdateById(EVALUATION_ID))
                .thenReturn(Mono.empty());

        StepVerifier.create(service.changeSiteEvaluation(
                        EVALUATION_ID, body(SUBCONTRACTOR_ID, TOMORROW_NINE)))
                .expectError(ResourceNotFoundException.class)
                .verify();
    }

    // -------------------------------------------------------------------------
    // Scheduled list
    // -------------------------------------------------------------------------

    @Test
    void scheduledEvaluations_areTheOnesNotCompletedYet() {
        SiteEvaluation scheduled = scheduledEvaluation();
        QuoteRequest quoteRequest = scheduledRequest();
        quoteRequest.setName("Marie Tremblay");

        when(quoteRequestService.findQuoteRequests(List.of(scheduled.quoteRequestId())))
                .thenReturn(Flux.just(quoteRequest));
        when(subcontractorService.findSubcontractors(List.of(SUBCONTRACTOR_ID)))
                .thenReturn(Flux.just(subcontractor(SUBCONTRACTOR_ID, "Camille Martin", true)));
        when(siteEvaluations.findAllByStatusOrderByStartsAtAscIdAsc(SiteEvaluationStatus.IN_PROGRESS))
                .thenReturn(Flux.just(scheduled));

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
        when(siteEvaluations.findByIdAndStatus(
                EVALUATION_ID, SiteEvaluationStatus.IN_PROGRESS))
                .thenReturn(Mono.empty());

        StepVerifier.create(service.getScheduledSiteEvaluation(EVALUATION_ID))
                .expectError(ResourceNotFoundException.class)
                .verify();
    }

    // -------------------------------------------------------------------------
    // Helpers
    // -------------------------------------------------------------------------

    private void submitEvaluationWithQuoteFailure(
            Throwable error,
            String expectedCode,
            String expectedDetail,
            String expectedMessage) {

        prepareValidSubmission();

        when(quoteService.calculateQuote(EVALUATION_ID))
                .thenReturn(Mono.error(error));

        when(quoteCalculationFailureWriter.save(any(QuoteCalculationFailure.class)))
                .thenReturn(Mono.empty());

        StepVerifier.create(service.submitSiteEvaluation(
                        EVALUATION_ID, CLERK_SUBJECT, validSubmissionRequest()))
                .assertNext(response ->
                        assertThat(response.outcome())
                                .isEqualTo(SubmissionOutcome.SAVED_QUOTE_FAILED))
                .verifyComplete();

        ArgumentCaptor<QuoteCalculationFailure> captor =
                ArgumentCaptor.forClass(QuoteCalculationFailure.class);

        verify(quoteCalculationFailureWriter).save(captor.capture());

        QuoteCalculationFailure failure = captor.getValue();

        assertThat(failure.siteEvaluationId()).isEqualTo(EVALUATION_ID);
        assertThat(failure.failureCode()).isEqualTo(expectedCode);
        assertThat(failure.failureDetail()).isEqualTo(expectedDetail);
        assertThat(failure.message()).isEqualTo(expectedMessage);
        assertThat(failure.failedAt()).isEqualTo(NOW);
    }

    private void prepareValidSubmission() {
        SiteEvaluation evaluation = new SiteEvaluation(
                EVALUATION_ID,
                42,
                SUBCONTRACTOR_ID,
                TOMORROW_NINE,
                TOMORROW_NINE.plusSeconds(3600),
                NOW,
                SiteEvaluationStatus.IN_PROGRESS,
                null,
                null,
                null,
                null
        );

        when(subcontractorService.getActiveLinkedSubcontractor(CLERK_SUBJECT))
                .thenReturn(Mono.just(subcontractor(SUBCONTRACTOR_ID, "Camille Martin", true)));

        when(siteEvaluations.findForUpdateById(EVALUATION_ID))
                .thenReturn(Mono.just(evaluation));

        when(siteEvaluations.save(any(SiteEvaluation.class)))
                .thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));

        when(windows.deleteBySiteEvaluationId(EVALUATION_ID))
                .thenReturn(Mono.empty());

        when(windows.saveAll(anyList()))
                .thenAnswer(invocation -> Flux.fromIterable(invocation.getArgument(0)));
    }

    private SiteEvaluationSubmissionRequest validSubmissionRequest() {
        WindowMeasurementRequestDto row = new WindowMeasurementRequestDto(
                "Living room",
                new BigDecimal("120"),
                new BigDecimal("118"),
                "cm",
                BigDecimal.ONE,
                null,
                "SOLAR",
                null,
                null
        );

        return new SiteEvaluationSubmissionRequest(
                List.of(row),
                null,
                new BigDecimal("2.5"),
                null
        );
    }

    private static SiteEvaluation completedEvaluation() {
        return new SiteEvaluation(
                EVALUATION_ID,
                42,
                SUBCONTRACTOR_ID,
                NOW.minus(Duration.ofHours(2)),
                NOW,
                NOW.minus(Duration.ofDays(2)),
                SiteEvaluationStatus.COMPLETED,
                NOW,
                "Moderate",
                new BigDecimal("2.50"),
                "Use the side door."
        );
    }

    private static Subcontractor subcontractor(int id, String name, boolean active) {
        return new Subcontractor(
                id,
                name,
                name.toLowerCase().replace(' ', '.') + "@example.com",
                "5145550100",
                active,
                "user_" + id,
                InvitationStatus.SENT,
                "inv_" + id
        );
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
        when(quoteRequests.findQuoteRequestByQuoteRequestId(QUOTE_REQUEST_ID))
                .thenReturn(Mono.just(newRequest()));
        when(subcontractors.findForUpdateById(SUBCONTRACTOR_ID))
                .thenReturn(Mono.just(subcontractor(SUBCONTRACTOR_ID, "Camille Martin", true)));
        when(siteEvaluations.existsBySubcontractorIdAndStartsAtBeforeAndEndsAtAfter(any(), any(), any()))
                .thenReturn(Mono.just(false));
        when(siteEvaluations.save(any(SiteEvaluation.class)))
                .thenAnswer(call -> Mono.just(call.getArgument(0)));
        when(quoteRequests.save(any(QuoteRequest.class)))
                .thenAnswer(call -> Mono.just(call.getArgument(0)));
    }

    private static SiteEvaluation scheduledEvaluation() {
        return evaluationAt(TOMORROW_NINE, SiteEvaluationStatus.IN_PROGRESS);
    }

    private static SiteEvaluation evaluationAt(Instant startsAt, SiteEvaluationStatus status) {
        return new SiteEvaluation(
                EVALUATION_ID,
                42,
                SUBCONTRACTOR_ID,
                startsAt,
                startsAt.plus(Duration.ofMinutes(DURATION_MINUTES)),
                NOW.minus(Duration.ofDays(3)),
                status,
                null,
                null,
                null,
                null
        );
    }

    private static QuoteRequest scheduledRequest() {
        QuoteRequest request = newRequest();
        request.setStatus(QuoteRequestStatus.EVALUATION_SCHEDULED);
        return request;
    }

    private void givenAChangeableEvaluation() {
        when(siteEvaluations.findForUpdateById(EVALUATION_ID))
                .thenReturn(Mono.just(scheduledEvaluation()));
        when(quoteRequests.findById(42))
                .thenReturn(Mono.just(scheduledRequest()));
        when(subcontractors.findForUpdateById(SUBCONTRACTOR_ID))
                .thenReturn(Mono.just(subcontractor(SUBCONTRACTOR_ID, "Camille Martin", true)));
        when(subcontractors.findForUpdateById(OTHER_SUBCONTRACTOR_ID))
                .thenReturn(Mono.just(subcontractor(OTHER_SUBCONTRACTOR_ID, "Jules Tremblay", true)));
        when(siteEvaluations.existsBySubcontractorIdAndStartsAtBeforeAndEndsAtAfterAndIdNot(
                any(), any(), any(), any()))
                .thenReturn(Mono.just(false));
        when(siteEvaluations.save(any(SiteEvaluation.class)))
                .thenAnswer(call -> Mono.just(call.getArgument(0)));
        when(notifications.save(any(SubcontractorNotification.class)))
                .thenAnswer(call -> Mono.just(call.getArgument(0)));
    }
}