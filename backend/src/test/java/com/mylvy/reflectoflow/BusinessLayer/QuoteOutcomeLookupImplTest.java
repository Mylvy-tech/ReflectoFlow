
package com.mylvy.reflectoflow.BusinessLayer;

import com.mylvy.reflectoflow.DataLayer.quote.QuoteEntity;
import com.mylvy.reflectoflow.DataLayer.quote.QuoteRepository;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.QuoteOutcomeStatus;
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
                    assertEquals(QuoteOutcomeStatus.DRAFT_READY, outcome.getStatus());

                    assertEquals(QUOTE_ID, outcome.getDraftQuote().getQuoteId());
                    assertEquals(new BigDecimal("1000.00"),
                            outcome.getDraftQuote().getMaterialAmount());
                    assertEquals(new BigDecimal("100.00"),
                            outcome.getDraftQuote().getLabourAmount());
                    assertEquals(new BigDecimal("1100.00"),
                            outcome.getDraftQuote().getSubtotal());
                    assertEquals(new BigDecimal("55.00"),
                            outcome.getDraftQuote().getGstAmount());
                    assertEquals(new BigDecimal("109.73"),
                            outcome.getDraftQuote().getQstAmount());
                    assertEquals(new BigDecimal("1264.73"),
                            outcome.getDraftQuote().getTotalAmount());
                    assertEquals("DRAFT", outcome.getDraftQuote().getStatus());
                })
                .verifyComplete();

        verify(quoteRepository).findBySiteEvaluationId(SITE_EVALUATION_ID);
    }

    @Test
    void findQuoteOutcomeReturnsUnknownWhenQuoteIsSent() {
        quote.setStatus("SENT");

        when(quoteRepository.findBySiteEvaluationId(SITE_EVALUATION_ID))
                .thenReturn(Mono.just(quote));

        StepVerifier.create(
                        quoteOutcomeLookup.findQuoteOutcome(SITE_EVALUATION_ID)
                )
                .assertNext(outcome -> {
                    assertEquals(QuoteOutcomeStatus.UNKNOWN, outcome.getStatus());
                    assertNull(outcome.getDraftQuote());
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
                    assertEquals(QuoteOutcomeStatus.UNKNOWN, outcome.getStatus());
                    assertNull(outcome.getDraftQuote());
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
                    assertEquals(QuoteOutcomeStatus.UNKNOWN, outcome.getStatus());
                    assertNull(outcome.getDraftQuote());
                })
                .verifyComplete();
    }

    @Test
    void shouldReturnUnknownWhenQuoteStatusIsNull() {
        quote.setStatus(null);

        when(quoteRepository.findBySiteEvaluationId(10))
                .thenReturn(Mono.just(quote));

        StepVerifier.create(quoteOutcomeLookup.findQuoteOutcome(10))
                .assertNext(outcome -> {
                    assertEquals(QuoteOutcomeStatus.UNKNOWN, outcome.getStatus());
                    assertNull(outcome.getDraftQuote());
                })
                .verifyComplete();

        verify(quoteRepository).findBySiteEvaluationId(10);
    }

    @Test
    void shouldPropagateRepositoryError() {
        RuntimeException exception = new RuntimeException("Database error");

        when(quoteRepository.findBySiteEvaluationId(10))
                .thenReturn(Mono.error(exception));

        StepVerifier.create(quoteOutcomeLookup.findQuoteOutcome(10))
                .expectErrorMatches(error -> error == exception)
                .verify();

        verify(quoteRepository).findBySiteEvaluationId(10);
    }

}
