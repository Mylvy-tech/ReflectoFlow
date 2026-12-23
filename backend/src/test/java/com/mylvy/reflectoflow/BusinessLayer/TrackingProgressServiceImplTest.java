package com.mylvy.reflectoflow.BusinessLayer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.mylvy.reflectoflow.DataLayer.quote.QuoteEntity;
import com.mylvy.reflectoflow.DataLayer.quote.QuoteLine;
import com.mylvy.reflectoflow.DataLayer.quote.QuoteLineRepository;
import com.mylvy.reflectoflow.DataLayer.quote.QuoteRepository;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequest;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequestStatus;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.RequestedProjectType;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.SiteEvaluation;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.SiteEvaluationRepository;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.SiteEvaluationStatus;
import com.mylvy.reflectoflow.MappingLayer.Tracking.TrackingResponseMapper;
import com.mylvy.reflectoflow.PresentationLayer.Tracking.TrackingStep;
import com.mylvy.reflectoflow.TestData;
import java.math.BigDecimal;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mapstruct.factory.Mappers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

// US-28: what the tracking page shows, for each step of a request
@ExtendWith(MockitoExtension.class)
class TrackingProgressServiceImplTest {

    private static final int REQUEST_ID = 12;
    private static final int EVALUATION_ID = 34;
    private static final int QUOTE_ID = 56;
    private static final Instant ASSIGNED_AT = Instant.parse("2026-11-03T15:00:00Z");
    private static final Instant STARTS_AT = Instant.parse("2026-11-10T14:00:00Z");
    private static final Instant ENDS_AT = Instant.parse("2026-11-10T16:00:00Z");
    private static final Instant COMPLETED_AT = Instant.parse("2026-11-10T16:30:00Z");
    // The draft is calculated on Tuesday, but the quote is only sent on Friday (review of PR #33)
    private static final Instant QUOTE_CREATED_AT = Instant.parse("2026-11-10T17:00:00Z");
    private static final Instant SENT_AT = Instant.parse("2026-11-13T15:00:00Z");
    private static final Instant EXPIRES_AT = Instant.parse("2026-12-13T15:00:00Z");

    @Mock
    private SiteEvaluationRepository siteEvaluationRepository;

    @Mock
    private QuoteRepository quoteRepository;

    @Mock
    private QuoteLineRepository quoteLineRepository;

    private TrackingProgressServiceImpl service;
    private QuoteRequest request;

    @BeforeEach
    void setUp() {
        // The real mapper: the tests also check the reference, date and project type are copied
        service = new TrackingProgressServiceImpl(siteEvaluationRepository, quoteRepository,
                quoteLineRepository, Mappers.getMapper(TrackingResponseMapper.class));
        request = TestData.entity("public-1");
        request.setId(REQUEST_ID);
    }

    private static SiteEvaluation evaluation(SiteEvaluationStatus status, Instant completedAt) {
        return new SiteEvaluation(EVALUATION_ID, REQUEST_ID, 7, STARTS_AT, ENDS_AT, ASSIGNED_AT,
                status, completedAt, null, null, null);
    }

    // A sent quote has its sent and expiry dates; a draft or reviewed quote has none
    private static QuoteEntity quote(String status) {
        boolean sent = "SENT".equals(status);
        return new QuoteEntity(QUOTE_ID, EVALUATION_ID, status,
                new BigDecimal("300.00"), new BigDecimal("150.00"), new BigDecimal("450.00"),
                new BigDecimal("0.0500"), new BigDecimal("22.50"),
                new BigDecimal("0.09975"), new BigDecimal("44.89"),
                new BigDecimal("517.39"), new BigDecimal("2.00"), new BigDecimal("75.00"), QUOTE_CREATED_AT,
                sent ? SENT_AT : null, sent ? EXPIRES_AT : null, null);
    }

    private void evaluationIs(SiteEvaluation evaluation) {
        when(siteEvaluationRepository.findByQuoteRequestId(REQUEST_ID)).thenReturn(Mono.just(evaluation));
    }

    // AC 1. Fails if a new request shows another step, or if the copied request fields are lost.
    @Test
    void newRequest_isReceived_withoutAppointmentOrQuote() {
        when(siteEvaluationRepository.findByQuoteRequestId(REQUEST_ID)).thenReturn(Mono.empty());

        StepVerifier.create(service.describe(request))
                .assertNext(page -> {
                    assertThat(page.getStep()).isEqualTo(TrackingStep.RECEIVED);
                    assertThat(page.getLastChangedAt()).isEqualTo(TestData.REQUESTED_AT);
                    assertThat(page.getEvaluationStartsAt()).isNull();
                    assertThat(page.getQuote()).isNull();
                    assertThat(page.getQuoteRequestId()).isEqualTo("public-1");
                    assertThat(page.getProjectType()).isEqualTo(RequestedProjectType.RESIDENTIAL);
                })
                .verifyComplete();
        verify(quoteRepository, never()).findBySiteEvaluationId(any());
    }

    // AC 1 and AC 2. Fails if the appointment is missing, or if the last change is not when it was scheduled.
    @Test
    void scheduledEvaluation_showsItsDateAndTime() {
        evaluationIs(evaluation(SiteEvaluationStatus.IN_PROGRESS, null));
        when(quoteRepository.findBySiteEvaluationId(EVALUATION_ID)).thenReturn(Mono.empty());

        StepVerifier.create(service.describe(request))
                .assertNext(page -> {
                    assertThat(page.getStep()).isEqualTo(TrackingStep.EVALUATION_SCHEDULED);
                    assertThat(page.getEvaluationStartsAt()).isEqualTo(STARTS_AT);
                    assertThat(page.getEvaluationEndsAt()).isEqualTo(ENDS_AT);
                    assertThat(page.getLastChangedAt()).isEqualTo(ASSIGNED_AT);
                })
                .verifyComplete();
    }

    // AC 4. Fails if a draft quote shows amounts, or if its lines are even read.
    // Also fails if the draft's creation (17:00, after the evaluation) counts as a change the Visitor sees.
    @Test
    void draftQuote_isBeingPrepared_andShowsNoAmounts() {
        evaluationIs(evaluation(SiteEvaluationStatus.COMPLETED, COMPLETED_AT));
        when(quoteRepository.findBySiteEvaluationId(EVALUATION_ID)).thenReturn(Mono.just(quote("DRAFT")));

        StepVerifier.create(service.describe(request))
                .assertNext(page -> {
                    assertThat(page.getStep()).isEqualTo(TrackingStep.QUOTE_IN_PREPARATION);
                    assertThat(page.getQuote()).isNull();
                    assertThat(page.getLastChangedAt()).isEqualTo(COMPLETED_AT);
                })
                .verifyComplete();
        verify(quoteLineRepository, never()).findAllByQuoteId(any());
    }

    // AC 4. A reviewed quote is not sent yet either. Fails if any status but SENT shows amounts.
    @Test
    void reviewedQuote_isStillBeingPrepared() {
        evaluationIs(evaluation(SiteEvaluationStatus.COMPLETED, COMPLETED_AT));
        when(quoteRepository.findBySiteEvaluationId(EVALUATION_ID)).thenReturn(Mono.just(quote("REVIEWED")));

        StepVerifier.create(service.describe(request))
                .assertNext(page -> {
                    assertThat(page.getStep()).isEqualTo(TrackingStep.QUOTE_IN_PREPARATION);
                    assertThat(page.getQuote()).isNull();
                })
                .verifyComplete();
    }

    // AC 1 and AC 3. Fails if a line, the labour, a tax, the total or the expiry date is missing,
    // or if the last change is when the draft was created (Tuesday) instead of when it was sent (Friday).
    @Test
    void sentQuote_showsEachLineAndTheTotals() {
        evaluationIs(evaluation(SiteEvaluationStatus.COMPLETED, COMPLETED_AT));
        when(quoteRepository.findBySiteEvaluationId(EVALUATION_ID)).thenReturn(Mono.just(quote("SENT")));
        when(quoteLineRepository.findAllByQuoteId(QUOTE_ID)).thenReturn(Flux.just(
                new QuoteLine(1, QUOTE_ID, 101, "SOLAR", new BigDecimal("2.0000"), new BigDecimal("100.00"),
                        new BigDecimal("200.00")),
                new QuoteLine(2, QUOTE_ID, 102, "PRIVACY", new BigDecimal("1.0000"), new BigDecimal("100.00"),
                        new BigDecimal("100.00"))));

        StepVerifier.create(service.describe(request))
                .assertNext(page -> {
                    assertThat(page.getStep()).isEqualTo(TrackingStep.QUOTE_SENT);
                    assertThat(page.getLastChangedAt()).isEqualTo(SENT_AT);
                    assertThat(page.getQuote().getSentAt()).isEqualTo(SENT_AT);
                    assertThat(page.getQuote().getExpiresAt()).isEqualTo(EXPIRES_AT);
                    assertThat(page.getQuote().getLines())
                            .extracting("filmType", "lineTotal")
                            .containsExactly(
                                    org.assertj.core.groups.Tuple.tuple("SOLAR", new BigDecimal("200.00")),
                                    org.assertj.core.groups.Tuple.tuple("PRIVACY", new BigDecimal("100.00")));
                    assertThat(page.getQuote().getLabourAmount()).isEqualByComparingTo("150.00");
                    assertThat(page.getQuote().getSubtotal()).isEqualByComparingTo("450.00");
                    assertThat(page.getQuote().getGstAmount()).isEqualByComparingTo("22.50");
                    assertThat(page.getQuote().getQstAmount()).isEqualByComparingTo("44.89");
                    assertThat(page.getQuote().getTotalAmount()).isEqualByComparingTo("517.39");
                })
                .verifyComplete();
    }

    // A cancelled request says so, whatever happened before. Fails if it still shows an earlier step.
    @Test
    void cancelledRequest_isCancelled() {
        request.setStatus(QuoteRequestStatus.CANCELLED);
        evaluationIs(evaluation(SiteEvaluationStatus.IN_PROGRESS, null));
        when(quoteRepository.findBySiteEvaluationId(EVALUATION_ID)).thenReturn(Mono.empty());

        StepVerifier.create(service.describe(request))
                .assertNext(page -> assertThat(page.getStep()).isEqualTo(TrackingStep.CANCELLED))
                .verifyComplete();
    }

    // A database error reaches the controller (500), it is not shown as "received".
    @Test
    void databaseError_isNotHidden() {
        when(siteEvaluationRepository.findByQuoteRequestId(REQUEST_ID))
                .thenReturn(Mono.error(new RuntimeException("db")));

        StepVerifier.create(service.describe(request))
                .expectErrorMessage("db")
                .verify();
    }
}
