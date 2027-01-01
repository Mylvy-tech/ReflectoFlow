package com.mylvy.reflectoflow.BusinessLayer;

import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.QuoteSummaryResponseDTO;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.QuoteReview;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.QuoteBreakdownResponseDTO;
import java.util.List;
import reactor.core.publisher.Mono;

public interface QuoteService {
    Mono<QuoteSummaryResponseDTO> calculateQuote(int siteEvaluationId);

    Mono<QuoteReview> review(int id, String subject);

    Mono<QuoteBreakdownResponseDTO> getProjectQuote(int quoteId);

    Mono<InstallationMaterials> getInstallationMaterials(int quoteId);

    record InstallationMaterials(long windowCount, List<String> filmTypes) {}

    Mono<QuoteReview> send(int id, String subject);

    Mono<QuoteProjectLink> findProjectLink(String quoteId);

    record QuoteProjectLink(int quoteId, int quoteRequestId) {
    }
}
