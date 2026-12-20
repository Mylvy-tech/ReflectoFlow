package com.mylvy.reflectoflow.BusinessLayer;

import com.mylvy.reflectoflow.DataLayer.quote.QuoteRepository;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.SiteEvaluationRepository;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

@Service
public class QuoteProjectLookupServiceImpl implements QuoteProjectLookup {
    private final QuoteRepository quotes;
    private final SiteEvaluationRepository evaluations;

    public QuoteProjectLookupServiceImpl(QuoteRepository quotes, SiteEvaluationRepository evaluations) {
        this.quotes = quotes;
        this.evaluations = evaluations;
    }

    @Override
    public Mono<QuoteProjectLink> findByQuoteId(String quoteId) {
        // RFS-19 will switch this lookup to the public Quote UUID. Projects keep their Quote foreign key.
        return Mono.fromCallable(() -> Integer.valueOf(quoteId))
                .flatMap(quotes::findById)
                .flatMap(quote -> evaluations.findById(quote.getSiteEvaluationId())
                        .map(evaluation -> new QuoteProjectLink(quote.getId(), evaluation.quoteRequestId())));
    }
}
