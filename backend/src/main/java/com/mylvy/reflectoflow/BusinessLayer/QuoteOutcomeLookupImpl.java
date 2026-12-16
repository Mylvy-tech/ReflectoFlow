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
        if ("SENT".equals(quote.getStatus())) {
            return new QuoteOutcomeResponseDTO(QuoteOutcomeStatus.SENT, null,
                    new QuoteOutcomeResponseDTO.SentQuote(
                            quote.getId(), quote.getSentAt(), quote.getExpiresAt()));
        }
        if (!"DRAFT".equals(quote.getStatus())) {
            return new QuoteOutcomeResponseDTO(
                    QuoteOutcomeStatus.UNKNOWN,
                    null
            );
        }

        QuoteDetailsResponseDTO details = QuoteDetailsResponseDTO.from(quote);

        return new QuoteOutcomeResponseDTO(
                QuoteOutcomeStatus.DRAFT_READY,
                details
        );
    }
}
