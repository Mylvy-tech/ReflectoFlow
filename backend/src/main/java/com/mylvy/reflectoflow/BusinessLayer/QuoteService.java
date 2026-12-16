package com.mylvy.reflectoflow.BusinessLayer;

import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.QuoteSummaryResponseDTO;
import reactor.core.publisher.Mono;

public interface QuoteService {
    Mono<QuoteSummaryResponseDTO> calculateQuote(int siteEvaluationId);
}
