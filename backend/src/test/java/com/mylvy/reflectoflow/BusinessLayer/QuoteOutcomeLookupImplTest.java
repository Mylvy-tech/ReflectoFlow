package com.mylvy.reflectoflow.BusinessLayer;

import com.mylvy.reflectoflow.DataLayer.quote.QuoteEntity;
import com.mylvy.reflectoflow.DataLayer.quote.QuoteRepository;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.QuoteOutcomeStatus;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.QuoteDetailsResponseDTO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class QuoteOutcomeLookupImplTest {

    private static final int SITE_EVALUATION_ID = 10;
    private static final int QUOTE_ID = 25;

    @Mock
    private QuoteRepository quoteRepository;

    @InjectMocks
    private QuoteOutcomeLookupImpl quoteOutcomeLookup;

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

        StepVerifier.create(
                        quoteOutcomeLookup.findQuoteOutcome(SITE_EVALUATION_ID)
                )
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
        quote.setSentAt(java.time.Instant.parse("2026-12-01T12:00:00Z"));
        quote.setExpiresAt(java.time.Instant.parse("2026-12-31T12:00:00Z"));

        when(quoteRepository.findBySiteEvaluationId(SITE_EVALUATION_ID))
                .thenReturn(Mono.just(quote));

        StepVerifier.create(
                        quoteOutcomeLookup.findQuoteOutcome(SITE_EVALUATION_ID)
                )
                .assertNext(outcome -> {
                    assertEquals(QuoteOutcomeStatus.SENT, outcome.status());
                    assertEquals(QUOTE_ID, outcome.sentQuote().quoteId());
                    assertEquals(quote.getSentAt(), outcome.sentQuote().sentAt());
                    assertEquals(quote.getExpiresAt(), outcome.sentQuote().expiresAt());
                    assertNull(outcome.draftQuote());
                })
                .verifyComplete();
    }

    @Test
    void findQuoteOutcomeReturnsUnknownWhenQuoteIsReviewed() {
        quote.setStatus("REVIEWED");

        when(quoteRepository.findBySiteEvaluationId(SITE_EVALUATION_ID))
                .thenReturn(Mono.just(quote));

        StepVerifier.create(
                        quoteOutcomeLookup.findQuoteOutcome(SITE_EVALUATION_ID)
                )
                .assertNext(outcome -> {
                    assertEquals(QuoteOutcomeStatus.UNKNOWN, outcome.status());
                    assertNull(outcome.draftQuote());
                })
                .verifyComplete();
    }

    @Test
    void findQuoteOutcomeReturnsUnknownWhenNoQuoteExists() {
        when(quoteRepository.findBySiteEvaluationId(SITE_EVALUATION_ID))
                .thenReturn(Mono.empty());

        StepVerifier.create(
                        quoteOutcomeLookup.findQuoteOutcome(SITE_EVALUATION_ID)
                )
                .assertNext(outcome -> {
                    assertEquals(QuoteOutcomeStatus.UNKNOWN, outcome.status());
                    assertNull(outcome.draftQuote());
                })
                .verifyComplete();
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
}
