package com.mylvy.reflectoflow.BusinessLayer;

import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.QuoteSummaryResponseDTO;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.QuoteReview;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.QuoteBreakdownResponseDTO;
import reactor.core.publisher.Mono;

public interface QuoteService {
    Mono<QuoteSummaryResponseDTO> calculateQuote(int siteEvaluationId);

    Mono<QuoteReview> review(int id, String subject);

    Mono<QuoteBreakdownResponseDTO> getProjectQuote(int quoteId);

    Mono<QuoteReview> send(int id, String subject);

    Mono<QuoteProjectLink> findProjectLink(String quoteId);

    record QuoteProjectLink(int quoteId, int quoteRequestId) {
    }
}
