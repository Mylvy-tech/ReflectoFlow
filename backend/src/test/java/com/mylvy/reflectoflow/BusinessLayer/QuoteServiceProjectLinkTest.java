package com.mylvy.reflectoflow.BusinessLayer;

import com.mylvy.reflectoflow.DataLayer.quote.QuoteEntity;
import com.mylvy.reflectoflow.DataLayer.quote.QuoteLineRepository;
import com.mylvy.reflectoflow.DataLayer.quote.QuoteRepository;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.SiteEvaluation;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.SiteEvaluationRepository;
import com.mylvy.reflectoflow.Exceptions.Exceptions.ResourceNotFoundException;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.mock;

@ExtendWith(MockitoExtension.class)
class QuoteServiceProjectLinkTest {
    @Mock QuoteRepository quotes;
    @Mock QuoteLineRepository quoteLines;
    @Mock SiteEvaluationRepository evaluations;
    @InjectMocks QuoteServiceImpl quoteService;

    @Test
    void findsTheQuoteAndItsRequestFromTheNumericQuoteReference() {
        var quote = new QuoteEntity();
        quote.setId(42);
        quote.setSiteEvaluationId(12);
        var evaluation = mock(SiteEvaluation.class);
        when(evaluation.quoteRequestId()).thenReturn(23);
        when(quotes.findById(42)).thenReturn(Mono.just(quote));
        when(evaluations.findById(12)).thenReturn(Mono.just(evaluation));

        StepVerifier.create(quoteService.findProjectLink("42"))
                .expectNext(new QuoteService.QuoteProjectLink(42, 23))
                .verifyComplete();
    }

    @Test
    void readsAnAcceptedQuoteForTheProject() {
        var quote = new QuoteEntity();
        quote.setId(42);
        quote.setStatus("ACCEPTED");
        quote.setSentAt(Instant.parse("2026-12-18T12:00:00Z"));
        when(quotes.findById(42)).thenReturn(Mono.just(quote));
        when(quoteLines.findAllByQuoteId(42)).thenReturn(Flux.empty());

        StepVerifier.create(quoteService.getProjectQuote(42))
                .assertNext(result -> {
                    assertThat(result.details().getQuoteId()).isEqualTo(42);
                    assertThat(result.details().getStatus()).isEqualTo("ACCEPTED");
                })
                .verifyComplete();
    }

    @Test
    void doesNotOpenAnUnsentQuoteAsAnApprovedProjectQuote() {
        var quote = new QuoteEntity();
        quote.setId(42);
        quote.setStatus("DRAFT");
        when(quotes.findById(42)).thenReturn(Mono.just(quote));

        StepVerifier.create(quoteService.getProjectQuote(42))
                .verifyError(ResourceNotFoundException.class);
    }
}
