package com.mylvy.reflectoflow.BusinessLayer;

import com.mylvy.reflectoflow.DataLayer.quote.QuoteProjectReader;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

@Service
public class QuoteProjectLookupServiceImpl implements QuoteProjectLookup {
    private final QuoteProjectReader reader;

    public QuoteProjectLookupServiceImpl(QuoteProjectReader reader) {
        this.reader = reader;
    }

    @Override
    public Mono<QuoteProjectLink> findByQuoteId(String quoteId) {
        // RFS-19 will switch this lookup to the public Quote UUID. Projects keep their Quote foreign key.
        return Mono.fromCallable(() -> Integer.valueOf(quoteId))
                .flatMap(reader::findQuoteProjectLink)
                .map(link -> new QuoteProjectLink(link.quoteId(), link.quoteRequestId()));
    }
}
