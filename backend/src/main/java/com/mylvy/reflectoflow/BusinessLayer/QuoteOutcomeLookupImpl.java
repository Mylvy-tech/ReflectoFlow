package com.mylvy.reflectoflow.BusinessLayer;

import com.mylvy.reflectoflow.DataLayer.quote.QuoteEntity;
import com.mylvy.reflectoflow.DataLayer.quote.QuoteRepository;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.QuoteOutcomeResponseDTO;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.QuoteOutcomeStatus;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.QuoteSummaryResponseDTO;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

@Service
public class QuoteOutcomeLookupImpl implements QuoteOutcomeLookup {

    private final QuoteRepository quoteRepository;

    public QuoteOutcomeLookupImpl(QuoteRepository quoteRepository) {
        this.quoteRepository = quoteRepository;
    }

    @Override
    public Mono<QuoteOutcomeResponseDTO> findQuoteOutcome(int siteEvaluationId) {
        return quoteRepository.findBySiteEvaluationId(siteEvaluationId)
                .map(this::toOutcome)
                .defaultIfEmpty(new QuoteOutcomeResponseDTO(
                        QuoteOutcomeStatus.UNKNOWN,
                        null
                ));
    }

    private QuoteOutcomeResponseDTO toOutcome(QuoteEntity quote) {
        if (!"DRAFT".equals(quote.getStatus())) {
            return new QuoteOutcomeResponseDTO(
                    QuoteOutcomeStatus.UNKNOWN,
                    null
            );
        }

        QuoteSummaryResponseDTO summary = new QuoteSummaryResponseDTO(
                quote.getId(),
                quote.getTotalAmount(),
                quote.getStatus()
        );

        return new QuoteOutcomeResponseDTO(
                QuoteOutcomeStatus.DRAFT_READY,
                summary
        );
    }
}