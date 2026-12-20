package com.mylvy.reflectoflow.BusinessLayer;

import com.mylvy.reflectoflow.DataLayer.quote.QuoteEntity;
import com.mylvy.reflectoflow.DataLayer.quote.QuoteRepository;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.SiteEvaluation;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.SiteEvaluationRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import static org.mockito.Mockito.when;
import static org.mockito.Mockito.mock;

@ExtendWith(MockitoExtension.class)
class QuoteProjectLookupServiceImplTest {
    @Mock QuoteRepository quotes;
    @Mock SiteEvaluationRepository evaluations;
    @InjectMocks QuoteProjectLookupServiceImpl lookup;

    @Test
    void findsTheQuoteAndItsRequestFromTheNumericQuoteReference() {
        var quote = new QuoteEntity();
        quote.setId(42);
        quote.setSiteEvaluationId(12);
        var evaluation = mock(SiteEvaluation.class);
        when(evaluation.quoteRequestId()).thenReturn(23);
        when(quotes.findById(42)).thenReturn(Mono.just(quote));
        when(evaluations.findById(12)).thenReturn(Mono.just(evaluation));

        StepVerifier.create(lookup.findByQuoteId("42"))
                .expectNext(new QuoteProjectLookup.QuoteProjectLink(42, 23))
                .verifyComplete();
    }
}
