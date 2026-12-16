package com.mylvy.reflectoflow.BusinessLayer;

import com.mylvy.reflectoflow.DataLayer.quote.Quote;
import com.mylvy.reflectoflow.DataLayer.quote.QuoteEntity;
import reactor.core.publisher.Mono;

public interface QuoteService {
    Mono<Quote> calculateQuote(int siteEvaluationId);
}
