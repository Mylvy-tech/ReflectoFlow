package com.mylvy.reflectoflow.BusinessLayer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.mylvy.reflectoflow.DataLayer.quote.QuoteCalculationFailure;
import com.mylvy.reflectoflow.DataLayer.quote.QuoteCalculationFailureRepository;
import com.mylvy.reflectoflow.DataLayer.quote.QuoteEntity;
import com.mylvy.reflectoflow.DataLayer.quote.QuoteLine;
import com.mylvy.reflectoflow.DataLayer.quote.QuoteLineRepository;
import com.mylvy.reflectoflow.DataLayer.quote.QuoteRepository;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.QuoteDetailsResponseDTO;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.QuoteOutcomeStatus;
import java.math.BigDecimal;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

@ExtendWith(MockitoExtension.class)
class QuoteOutcomeLookupImplTest {

    private static final int SITE_EVALUATION_ID = 10;
    private static final int QUOTE_ID = 25;

    @Mock
    private QuoteRepository quoteRepository;

    @Mock
    private QuoteCalculationFailureRepository failureRepository;

    @InjectMocks
    private QuoteOutcomeLookupImpl quoteOutcomeLookup;

    @Mock
    private QuoteLineRepository quoteLineRepository;

    private QuoteEntity quote;

    @BeforeEach
    void setUp() {
        quote = new QuoteEntity();
        quote.setId(QUOTE_ID);
        quote.setSiteEvaluationId(SITE_EVALUATION_ID);
        quote.setStatus("DRAFT");
        quote.setMaterialAmount(new BigDecimal("1000.00"));
        quote.setLabourAmount(new BigDecimal("100.00"));
        quote.setSubtotal(new BigDecimal("1100.00"));
        quote.setGstAmount(new BigDecimal("55.00"));
        quote.setQstAmount(new BigDecimal("109.73"));
        quote.setTotalAmount(new BigDecimal("1264.73"));
    }

    @Test
    void findQuoteOutcomeReturnsDraftReadyWhenDraftQuoteExists() {
        when(quoteRepository.findBySiteEvaluationId(SITE_EVALUATION_ID))
                .thenReturn(Mono.just(quote));
        when(quoteLineRepository.findAllByQuoteId(QUOTE_ID))
                .thenReturn(Flux.empty());
        StepVerifier.create(quoteOutcomeLookup.findQuoteOutcome(SITE_EVALUATION_ID))
                .assertNext(outcome -> {
                    assertEquals(QuoteOutcomeStatus.DRAFT_READY, outcome.status());

                    QuoteDetailsResponseDTO draftQuote = outcome.draftQuote();

                    assertEquals(QUOTE_ID, draftQuote.getQuoteId());
                    assertEquals(new BigDecimal("1000.00"), draftQuote.getMaterialAmount());
                    assertEquals(new BigDecimal("100.00"), draftQuote.getLabourAmount());
                    assertEquals(new BigDecimal("1100.00"), draftQuote.getSubtotal());
                    assertEquals(new BigDecimal("55.00"), draftQuote.getGstAmount());
                    assertEquals(new BigDecimal("109.73"), draftQuote.getQstAmount());
                    assertEquals(new BigDecimal("1264.73"), draftQuote.getTotalAmount());
                    assertEquals("DRAFT", draftQuote.getStatus());
                })
                .verifyComplete();

        verify(quoteRepository).findBySiteEvaluationId(SITE_EVALUATION_ID);
    }

    @Test
    void findQuoteOutcomeReturnsSentQuoteAfterReload() {
        quote.setStatus("SENT");
        quote.setSentAt(Instant.parse("2026-12-01T12:00:00Z"));
        quote.setExpiresAt(Instant.parse("2026-12-31T12:00:00Z"));

        when(quoteRepository.findBySiteEvaluationId(SITE_EVALUATION_ID))
                .thenReturn(Mono.just(quote));

        StepVerifier.create(quoteOutcomeLookup.findQuoteOutcome(SITE_EVALUATION_ID))
                .assertNext(outcome -> {
                    assertEquals(QuoteOutcomeStatus.SENT, outcome.status());
                    assertEquals(QUOTE_ID, outcome.sentQuote().quoteId());
                    assertEquals(quote.getSentAt(), outcome.sentQuote().sentAt());
                    assertEquals(quote.getExpiresAt(), outcome.sentQuote().expiresAt());
                    assertNull(outcome.draftQuote());
                })
                .verifyComplete();
    }

    // US-18: after the Client answers, the Subcontractor must still see that the quote was sent.
    // Fails if an accepted or expired quote goes back to "not sent".
    @ParameterizedTest
    @ValueSource(strings = {"ACCEPTED", "EXPIRED"})
    void findQuoteOutcomeStaysSentAfterTheClientAnswers(String status) {
        quote.setStatus(status);
        when(quoteRepository.findBySiteEvaluationId(SITE_EVALUATION_ID))
                .thenReturn(Mono.just(quote));

        StepVerifier.create(quoteOutcomeLookup.findQuoteOutcome(SITE_EVALUATION_ID))
                .assertNext(outcome -> {
                    assertEquals(QuoteOutcomeStatus.SENT, outcome.status());
                    assertEquals(QUOTE_ID, outcome.sentQuote().quoteId());
                })
                .verifyComplete();
    }

    @Test
    void findQuoteOutcomeReturnsUnknownWhenQuoteIsReviewed() {
        quote.setStatus("REVIEWED");

        when(quoteRepository.findBySiteEvaluationId(SITE_EVALUATION_ID))
                .thenReturn(Mono.just(quote));

        StepVerifier.create(quoteOutcomeLookup.findQuoteOutcome(SITE_EVALUATION_ID))
                .assertNext(outcome -> {
                    assertEquals(QuoteOutcomeStatus.UNKNOWN, outcome.status());
                    assertNull(outcome.draftQuote());
                })
                .verifyComplete();
    }

    @Test
    void findQuoteOutcomeReturnsUnknownWhenNoQuoteOrFailureExists() {
        when(quoteRepository.findBySiteEvaluationId(SITE_EVALUATION_ID))
                .thenReturn(Mono.empty());

        when(failureRepository.findById(SITE_EVALUATION_ID))
                .thenReturn(Mono.empty());

        StepVerifier.create(quoteOutcomeLookup.findQuoteOutcome(SITE_EVALUATION_ID))
                .assertNext(outcome -> {
                    assertEquals(QuoteOutcomeStatus.UNKNOWN, outcome.status());
                    assertNull(outcome.draftQuote());
                })
                .verifyComplete();

        verify(quoteRepository).findBySiteEvaluationId(SITE_EVALUATION_ID);
        verify(failureRepository).findById(SITE_EVALUATION_ID);
    }

    @Test
    void shouldReturnUnknownWhenQuoteStatusIsNull() {
        quote.setStatus(null);

        when(quoteRepository.findBySiteEvaluationId(SITE_EVALUATION_ID))
                .thenReturn(Mono.just(quote));

        StepVerifier.create(quoteOutcomeLookup.findQuoteOutcome(SITE_EVALUATION_ID))
                .assertNext(outcome -> {
                    assertEquals(QuoteOutcomeStatus.UNKNOWN, outcome.status());
                    assertNull(outcome.draftQuote());
                })
                .verifyComplete();

        verify(quoteRepository).findBySiteEvaluationId(SITE_EVALUATION_ID);
    }

    @Test
    void shouldPropagateRepositoryError() {
        RuntimeException exception = new RuntimeException("Database error");

        when(quoteRepository.findBySiteEvaluationId(SITE_EVALUATION_ID))
                .thenReturn(Mono.error(exception));

        StepVerifier.create(quoteOutcomeLookup.findQuoteOutcome(SITE_EVALUATION_ID))
                .expectErrorMatches(error -> error == exception)
                .verify();

        verify(quoteRepository).findBySiteEvaluationId(SITE_EVALUATION_ID);
    }

    @Test
    void findQuoteOutcomeReturnsCalculationFailureDetails() {
        QuoteCalculationFailure failure = new QuoteCalculationFailure(
                SITE_EVALUATION_ID,
                "MISSING_FILM_PRICE",
                "PRIVACY",
                "No configured price for film type: PRIVACY",
                Instant.parse("2026-12-16T12:00:00Z")
        );

        when(quoteRepository.findBySiteEvaluationId(SITE_EVALUATION_ID))
                .thenReturn(Mono.empty());

        when(failureRepository.findById(SITE_EVALUATION_ID))
                .thenReturn(Mono.just(failure));

        StepVerifier.create(quoteOutcomeLookup.findQuoteOutcome(SITE_EVALUATION_ID))
                .assertNext(outcome -> {
                    assertEquals(QuoteOutcomeStatus.CALCULATION_FAILED, outcome.status());
                    assertNull(outcome.draftQuote());
                    assertEquals("MISSING_FILM_PRICE", outcome.failureCode());
                    assertEquals("PRIVACY", outcome.failureDetail());
                    assertEquals(
                            "No configured price for film type: PRIVACY",
                            outcome.failureMessage()
                    );
                })
                .verifyComplete();
    }

    @Test
    void findQuoteOutcomeReturnsDraftReadyWithMappedLineItems() {
        QuoteLine line = new QuoteLine(
                1,
                QUOTE_ID,
                101,
                "PRIVACY",
                new BigDecimal("2.50"),
                new BigDecimal("45.00"),
                new BigDecimal("112.50")
        );

        when(quoteRepository.findBySiteEvaluationId(SITE_EVALUATION_ID))
                .thenReturn(Mono.just(quote));

        when(quoteLineRepository.findAllByQuoteId(QUOTE_ID))
                .thenReturn(Flux.just(line));

        StepVerifier.create(quoteOutcomeLookup.findQuoteOutcome(SITE_EVALUATION_ID))
                .assertNext(outcome -> {
                    assertEquals(QuoteOutcomeStatus.DRAFT_READY, outcome.status());

                    QuoteDetailsResponseDTO draftQuote = outcome.draftQuote();

                    assertEquals(1, draftQuote.getLineItems().size());

                    QuoteDetailsResponseDTO.LineItem item = draftQuote.getLineItems().get(0);

                    assertEquals("PRIVACY", item.description());
                    assertEquals(new BigDecimal("2.50"), item.quantity());
                    assertEquals("m²", item.unit());
                    assertEquals(new BigDecimal("45.00"), item.unitPrice());
                    assertEquals(new BigDecimal("112.50"), item.lineTotal());
                })
                .verifyComplete();

        verify(quoteLineRepository).findAllByQuoteId(QUOTE_ID);
    }
}