package com.mylvy.reflectoflow.BusinessLayer;

import com.mylvy.reflectoflow.DataLayer.Subcontractor.Subcontractor;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequest;
import java.time.Instant;
import reactor.core.publisher.Mono;

public interface SiteEvaluationEmailService {

    Mono<Void> sendAssignment(Subcontractor subcontractor, QuoteRequest quoteRequest, Integer siteEvaluationId, Instant startsAt);
}
