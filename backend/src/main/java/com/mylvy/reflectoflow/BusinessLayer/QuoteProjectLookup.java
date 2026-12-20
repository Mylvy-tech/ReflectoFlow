package com.mylvy.reflectoflow.BusinessLayer;

import reactor.core.publisher.Mono;

public interface QuoteProjectLookup {
    Mono<QuoteProjectLink> findByQuoteId(String quoteId);

    record QuoteProjectLink(int quoteId, int quoteRequestId) {
    }
}
