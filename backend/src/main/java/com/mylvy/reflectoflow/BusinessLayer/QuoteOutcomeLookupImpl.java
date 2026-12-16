package com.mylvy.reflectoflow.BusinessLayer;

import com.mylvy.reflectoflow.DataLayer.quote.QuoteEntity;
import com.mylvy.reflectoflow.DataLayer.quote.QuoteRepository;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.QuoteDetailsResponseDTO;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.QuoteOutcomeResponseDTO;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.QuoteOutcomeStatus;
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

        QuoteDetailsResponseDTO details = new QuoteDetailsResponseDTO(
                quote.getId(),
                quote.getMaterialAmount(),
                quote.getLabourAmount(),
                quote.getSubtotal(),
                quote.getGstAmount(),
                quote.getQstAmount(),
                quote.getTotalAmount(),
                quote.getStatus(),
                quote.getGstRate(),
                quote.getQstRate(),
                quote.getLabourHours(),
                quote.getHourlyRate()
        );

        return new QuoteOutcomeResponseDTO(
                QuoteOutcomeStatus.DRAFT_READY,
                details
        );
    }}