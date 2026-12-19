package com.mylvy.reflectoflow.BusinessLayer;

import com.mylvy.reflectoflow.BusinessLayer.quotePricing.QuotePricingService;
import com.mylvy.reflectoflow.DataLayer.quote.QuoteEntity;
import com.mylvy.reflectoflow.DataLayer.quote.QuoteLine;
import com.mylvy.reflectoflow.DataLayer.quote.QuoteLineRepository;
import com.mylvy.reflectoflow.DataLayer.quote.QuoteRepository;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequestRepository;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.SiteEvaluation;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.SiteEvaluationRepository;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.SiteEvaluationStatus;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.WindowMeasurement;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.WindowMeasurementRepository;
import com.mylvy.reflectoflow.Email.EmailSender;
import com.mylvy.reflectoflow.Exceptions.Exceptions.QuoteCalculationException;
import com.mylvy.reflectoflow.PresentationLayer.quotePricing.FilmPriceResponseDTO;
import com.mylvy.reflectoflow.PresentationLayer.quotePricing.LabourRateResponseDTO;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.Mock;
import org.springframework.context.MessageSource;
import org.springframework.transaction.reactive.TransactionalOperator;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyIterable;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class QuoteServiceImplTest {

    private static final int EVALUATION_ID = 1;

    private static final Clock FIXED_CLOCK = Clock.fixed(
            Instant.parse("2026-12-15T12:00:00Z"),
            ZoneOffset.UTC
    );

    @Mock
    private SiteEvaluationRepository siteEvaluationRepository;

    @Mock
    private WindowMeasurementRepository windowMeasurementRepository;

    @Mock
    private QuoteRepository quoteRepository;

    @Mock
    private QuoteLineRepository quoteLineRepository;

    @Mock
    private QuotePricingService quotePricingService;

    @Mock
    private TransactionalOperator transactionalOperator;

    private QuoteServiceImpl quoteService;

    @BeforeEach
    void setUp() {
        quoteService = new QuoteServiceImpl(
                siteEvaluationRepository,
                windowMeasurementRepository,
                quoteRepository,
                quoteLineRepository,
                quotePricingService,
                transactionalOperator,
                FIXED_CLOCK,
                mock(QuoteRequestRepository.class),
                mock(TrackingLinkService.class),
                mock(EmailSender.class),
                mock(MessageSource.class)
        );

        when(transactionalOperator.transactional(any(Mono.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    // ---------------------------------------------------------
    // Successful quote calculation
    // ---------------------------------------------------------

    @Test
    void calculateQuote_createsDraftQuoteWithCorrectAmounts() {

        SiteEvaluation evaluation = createEvaluation(
                SiteEvaluationStatus.COMPLETED,
                new BigDecimal("2.00")
        );

        WindowMeasurement window = createWindow(
                10,
                "100",
                "200",
                1,
                "PRIVACY"
        );

        mockEvaluation(evaluation, List.of(window));

        mockFilmPrice("PRIVACY", "45.00");
        mockLabourRate("55.00");

        when(quoteRepository.save(any(QuoteEntity.class)))
                .thenAnswer(invocation -> {
                    QuoteEntity quote = invocation.getArgument(0);
                    quote.setId(100);
                    return Mono.just(quote);
                });

        when(quoteLineRepository.saveAll(anyIterable()))
                .thenAnswer(invocation -> {
                    Iterable<QuoteLine> lines = invocation.getArgument(0);
                    return Flux.fromIterable(lines);
                });

        StepVerifier.create(quoteService.calculateQuote(EVALUATION_ID))
                .assertNext(quote -> {
                    assertThat(quote.quoteId()).isEqualTo(100);
                    assertThat(quote.status()).isEqualTo("DRAFT");

                    // 1m x 2m x $45 = $90
                    // Labour: 2h x $55 = $110
                    // Subtotal: $200
                    // GST: $10
                    // QST: $19.95
                    // Total: $229.95
                    assertThat(quote.totalAmount())
                            .isEqualByComparingTo("229.95");
                })
                .verifyComplete();

        verify(quoteRepository).save(any(QuoteEntity.class));
        verify(quoteLineRepository).saveAll(anyIterable());
    }

    @Test
    void calculateQuote_sumsMaterialCostsForMultipleWindows() {

        SiteEvaluation evaluation = createEvaluation(
                SiteEvaluationStatus.COMPLETED,
                new BigDecimal("1.00")
        );

        WindowMeasurement firstWindow = createWindow(
                10, "100", "200", 1, "PRIVACY"
        );

        WindowMeasurement secondWindow = createWindow(
                11, "100", "100", 2, "HEAT"
        );

        mockEvaluation(evaluation, List.of(firstWindow, secondWindow));

        mockFilmPrice("PRIVACY", "45.00");
        mockFilmPrice("HEAT", "65.00");
        mockLabourRate("55.00");

        when(quoteRepository.save(any(QuoteEntity.class)))
                .thenAnswer(invocation -> {
                    QuoteEntity quote = invocation.getArgument(0);
                    quote.setId(100);
                    return Mono.just(quote);
                });

        when(quoteLineRepository.saveAll(anyIterable()))
                .thenAnswer(invocation ->
                        Flux.fromIterable(
                                (Iterable<QuoteLine>) invocation.getArgument(0)
                        ));

        StepVerifier.create(quoteService.calculateQuote(EVALUATION_ID))
                .assertNext(quote -> {
                    // First: 2m² x $45 = $90
                    // Second: 2m² x $65 = $130
                    // Material: $220
                    // Labour: $55
                    // Subtotal: $275
                    // GST: $13.75
                    // QST: $27.43
                    // Total: $316.18
                    assertThat(quote.totalAmount())
                            .isEqualByComparingTo("316.18");
                })
                .verifyComplete();

        verify(quotePricingService).getFilmPrice("PRIVACY");
        verify(quotePricingService).getFilmPrice("HEAT");
    }

    @Test
    void calculateQuote_preservesSmallWindowAreaPrecision() {

        SiteEvaluation evaluation = createEvaluation(
                SiteEvaluationStatus.COMPLETED,
                new BigDecimal("1.00")
        );

        WindowMeasurement window = createWindow(
                10,
                "0.50",
                "0.50",
                1,
                "PRIVACY"
        );

        mockEvaluation(evaluation, List.of(window));

        mockFilmPrice("PRIVACY", "45.00");
        mockLabourRate("55.00");

        when(quoteRepository.save(any(QuoteEntity.class)))
                .thenAnswer(invocation -> {
                    QuoteEntity quote = invocation.getArgument(0);
                    quote.setId(100);
                    return Mono.just(quote);
                });

        when(quoteLineRepository.saveAll(anyIterable()))
                .thenAnswer(invocation -> {
                    Iterable<QuoteLine> lines = invocation.getArgument(0);
                    return Flux.fromIterable(lines);
                });

        StepVerifier.create(quoteService.calculateQuote(EVALUATION_ID))
                .expectNextCount(1)
                .verifyComplete();

        ArgumentCaptor<Iterable<QuoteLine>> captor =
                ArgumentCaptor.forClass(Iterable.class);

        verify(quoteLineRepository).saveAll(captor.capture());

        QuoteLine savedLine = captor.getValue().iterator().next();

        assertThat(savedLine.getAreaSqm())
                .isEqualByComparingTo("0.00002500");
    }

    @Test
    void calculateQuote_returnsExistingQuoteWithoutCreatingAnother() {

        QuoteEntity existingQuote = createQuoteEntity(
                100,
                EVALUATION_ID,
                "DRAFT",
                "229.95"
        );

        when(quoteRepository.findBySiteEvaluationId(EVALUATION_ID))
                .thenReturn(Mono.just(existingQuote));

        StepVerifier.create(quoteService.calculateQuote(EVALUATION_ID))
                .assertNext(quote -> {
                    assertThat(quote.quoteId()).isEqualTo(100);
                    assertThat(quote.status()).isEqualTo("DRAFT");
                    assertThat(quote.totalAmount())
                            .isEqualByComparingTo("229.95");
                })
                .verifyComplete();

        verify(quoteRepository, never()).save(any());
        verify(siteEvaluationRepository, never()).findById(EVALUATION_ID);
        verifyNoInteractions(windowMeasurementRepository);
    }

    // ---------------------------------------------------------
    // Validation and error cases
    // ---------------------------------------------------------

    @Test
    void calculateQuote_returnsErrorWhenEvaluationDoesNotExist() {

        when(quoteRepository.findBySiteEvaluationId(EVALUATION_ID))
                .thenReturn(Mono.empty());

        when(siteEvaluationRepository.findById(EVALUATION_ID))
                .thenReturn(Mono.empty());

        StepVerifier.create(quoteService.calculateQuote(EVALUATION_ID))
                .expectErrorMatches(error ->
                        error instanceof IllegalArgumentException
                                && error.getMessage().contains("Site evaluation not found"))
                .verify();

        verify(quoteRepository, never()).save(any());
    }

    @Test
    void calculateQuote_returnsErrorWhenEvaluationIsNotCompleted() {

        SiteEvaluation evaluation = createEvaluation(
                SiteEvaluationStatus.IN_PROGRESS,
                new BigDecimal("2.00")
        );

        when(quoteRepository.findBySiteEvaluationId(EVALUATION_ID))
                .thenReturn(Mono.empty());

        when(siteEvaluationRepository.findById(EVALUATION_ID))
                .thenReturn(Mono.just(evaluation));

        StepVerifier.create(quoteService.calculateQuote(EVALUATION_ID))
                .expectError(IllegalStateException.class)
                .verify();

        verifyNoInteractions(windowMeasurementRepository);
        verify(quoteRepository, never()).save(any());
    }

    @Test
    void calculateQuote_returnsErrorWhenEstimatedHoursAreMissing() {

        SiteEvaluation evaluation = createEvaluation(
                SiteEvaluationStatus.COMPLETED,
                null
        );

        when(quoteRepository.findBySiteEvaluationId(EVALUATION_ID))
                .thenReturn(Mono.empty());

        when(siteEvaluationRepository.findById(EVALUATION_ID))
                .thenReturn(Mono.just(evaluation));

        StepVerifier.create(quoteService.calculateQuote(EVALUATION_ID))
                .expectErrorSatisfies(error ->
                        assertCalculationFailure(error, "INVALID_WORK_HOURS", null))
                .verify();

        verifyNoInteractions(windowMeasurementRepository);
        verify(quoteRepository, never()).save(any());
    }

    @Test
    void calculateQuote_returnsErrorWhenNoWindowsExist() {

        SiteEvaluation evaluation = createEvaluation(
                SiteEvaluationStatus.COMPLETED,
                new BigDecimal("2.00")
        );

        when(quoteRepository.findBySiteEvaluationId(EVALUATION_ID))
                .thenReturn(Mono.empty());

        when(siteEvaluationRepository.findById(EVALUATION_ID))
                .thenReturn(Mono.just(evaluation));

        when(windowMeasurementRepository
                .findAllBySiteEvaluationIdOrderById(EVALUATION_ID))
                .thenReturn(Flux.empty());

        StepVerifier.create(quoteService.calculateQuote(EVALUATION_ID))
                .expectErrorSatisfies(error ->
                        assertCalculationFailure(error, "NO_WINDOW_MEASUREMENTS", null))
                .verify();

        verify(quoteRepository, never()).save(any());
    }

    @Test
    void calculateQuote_returnsErrorWhenFilmPriceIsMissing() {

        SiteEvaluation evaluation = createEvaluation(
                SiteEvaluationStatus.COMPLETED,
                new BigDecimal("2.00")
        );

        WindowMeasurement window = createWindow(
                10, "100", "200", 1, "PRIVACY"
        );

        when(quoteRepository.findBySiteEvaluationId(EVALUATION_ID))
                .thenReturn(Mono.empty());

        when(siteEvaluationRepository.findById(EVALUATION_ID))
                .thenReturn(Mono.just(evaluation));

        when(windowMeasurementRepository
                .findAllBySiteEvaluationIdOrderById(EVALUATION_ID))
                .thenReturn(Flux.just(window));

        when(quotePricingService.getFilmPrice("PRIVACY"))
                .thenReturn(Mono.empty());

        mockLabourRate("55.00");

        StepVerifier.create(quoteService.calculateQuote(EVALUATION_ID))
                .expectErrorSatisfies(error ->
                        assertCalculationFailure(error, "MISSING_FILM_PRICE", "PRIVACY"))
                .verify();

        verify(quoteRepository, never()).save(any());
    }

    @Test
    void calculateQuote_returnsErrorWhenLabourRateIsMissing() {

        SiteEvaluation evaluation = createEvaluation(
                SiteEvaluationStatus.COMPLETED,
                new BigDecimal("2.00")
        );

        WindowMeasurement window = createWindow(
                10, "100", "200", 1, "PRIVACY"
        );

        when(quoteRepository.findBySiteEvaluationId(EVALUATION_ID))
                .thenReturn(Mono.empty());

        when(siteEvaluationRepository.findById(EVALUATION_ID))
                .thenReturn(Mono.just(evaluation));

        when(windowMeasurementRepository
                .findAllBySiteEvaluationIdOrderById(EVALUATION_ID))
                .thenReturn(Flux.just(window));

        mockFilmPrice("PRIVACY", "45.00");

        when(quotePricingService.getLabourRate())
                .thenReturn(Mono.empty());

        StepVerifier.create(quoteService.calculateQuote(EVALUATION_ID))
                .expectErrorSatisfies(error ->
                        assertCalculationFailure(error, "MISSING_LABOUR_RATE", null))
                .verify();

        verify(quoteRepository, never()).save(any());
    }

    @Test
    void calculateQuote_returnsErrorWhenWindowDimensionsAreInvalid() {

        SiteEvaluation evaluation = createEvaluation(
                SiteEvaluationStatus.COMPLETED,
                new BigDecimal("2.00")
        );

        WindowMeasurement window = createWindow(
                10, "0", "200", 1, "PRIVACY"
        );

        when(quoteRepository.findBySiteEvaluationId(EVALUATION_ID))
                .thenReturn(Mono.empty());

        when(siteEvaluationRepository.findById(EVALUATION_ID))
                .thenReturn(Mono.just(evaluation));

        when(windowMeasurementRepository
                .findAllBySiteEvaluationIdOrderById(EVALUATION_ID))
                .thenReturn(Flux.just(window));

        mockLabourRate("55.00");

        StepVerifier.create(quoteService.calculateQuote(EVALUATION_ID))
                .expectErrorSatisfies(error ->
                        assertCalculationFailure(error, "INVALID_WINDOW_MEASUREMENT", "10"))
                .verify();

        verify(quoteRepository, never()).save(any());
    }

    private static void assertCalculationFailure(
            Throwable error, String expectedCode, String expectedDetail) {

        assertThat(error).isInstanceOf(QuoteCalculationException.class);

        QuoteCalculationException failure = (QuoteCalculationException) error;
        assertThat(failure.getCode()).isEqualTo(expectedCode);
        assertThat(failure.getDetail()).isEqualTo(expectedDetail);
    }

    // ---------------------------------------------------------
    // Test data helpers
    // ---------------------------------------------------------

    private void mockEvaluation(
            SiteEvaluation evaluation,
            List<WindowMeasurement> windows) {

        when(quoteRepository.findBySiteEvaluationId(EVALUATION_ID))
                .thenReturn(Mono.empty());

        when(siteEvaluationRepository.findById(EVALUATION_ID))
                .thenReturn(Mono.just(evaluation));

        when(windowMeasurementRepository
                .findAllBySiteEvaluationIdOrderById(EVALUATION_ID))
                .thenReturn(Flux.fromIterable(windows));
    }

    private void mockFilmPrice(String filmType, String price) {

        FilmPriceResponseDTO response = mock(FilmPriceResponseDTO.class);

        when(response.getFilmType()).thenReturn(filmType);
        when(response.getPricePerSqm()).thenReturn(new BigDecimal(price));

        when(quotePricingService.getFilmPrice(filmType))
                .thenReturn(Mono.just(response));
    }

    private void mockLabourRate(String hourlyRate) {

        LabourRateResponseDTO response = mock(LabourRateResponseDTO.class);

        lenient().when(response.getHourlyRate())
                .thenReturn(new BigDecimal(hourlyRate));

        when(quotePricingService.getLabourRate())
                .thenReturn(Mono.just(response));
    }

    private SiteEvaluation createEvaluation(
            SiteEvaluationStatus status,
            BigDecimal hours) {

        return new SiteEvaluation(
                EVALUATION_ID,
                1,
                1,
                Instant.now(FIXED_CLOCK),
                Instant.now(FIXED_CLOCK),
                Instant.now(FIXED_CLOCK),
                status,
                Instant.now(FIXED_CLOCK),
                "NORMAL",
                hours,
                "Test evaluation"
        );
    }

    private WindowMeasurement createWindow(
            int id,
            String width,
            String height,
            int quantity,
            String filmType) {

        WindowMeasurement window = mock(WindowMeasurement.class);

        lenient().when(window.getId()).thenReturn(id);
        lenient().when(window.getWidth()).thenReturn(new BigDecimal(width));
        lenient().when(window.getHeight()).thenReturn(new BigDecimal(height));
        lenient().when(window.getQuantity()).thenReturn(quantity);
        lenient().when(window.getRecommendedFilm()).thenReturn(
                com.mylvy.reflectoflow.DataLayer.siteEvaluation.QuoteFilmType
                        .valueOf(filmType)
        );

        return window;
    }

    private QuoteEntity createQuoteEntity(
            int id,
            int evaluationId,
            String status,
            String totalAmount) {

        QuoteEntity quote = new QuoteEntity();

        quote.setId(id);
        quote.setSiteEvaluationId(evaluationId);
        quote.setStatus(status);
        quote.setTotalAmount(new BigDecimal(totalAmount));

        return quote;
    }
}