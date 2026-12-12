package com.mylvy.reflectoflow.BusinessLayer;

import com.mylvy.reflectoflow.DataLayer.quote.Quote;
import reactor.core.publisher.Mono;

public interface QuoteService {
    Mono<Quote> calculateQuote(int siteEvaluationId);
}
