package com.mylvy.reflectoflow.BusinessLayer;

import com.mylvy.reflectoflow.DataLayer.quote.QuoteProjectReader;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class QuoteProjectLookupServiceImplTest {
    @Mock QuoteProjectReader reader;
    @InjectMocks QuoteProjectLookupServiceImpl lookup;

    @Test
    void findsTheQuoteAndItsRequestFromTheNumericQuoteReference() {
        when(reader.findQuoteProjectLink(42)).thenReturn(Mono.just(new QuoteProjectReader.Link(42, 23)));

        StepVerifier.create(lookup.findByQuoteId("42"))
                .expectNext(new QuoteProjectLookup.QuoteProjectLink(42, 23))
                .verifyComplete();
    }
}
