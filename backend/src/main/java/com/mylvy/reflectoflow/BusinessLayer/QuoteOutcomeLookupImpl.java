package com.mylvy.reflectoflow.BusinessLayer;

import com.mylvy.reflectoflow.DataLayer.quote.QuoteCalculationFailure;
import com.mylvy.reflectoflow.DataLayer.quote.QuoteCalculationFailureRepository;
import com.mylvy.reflectoflow.DataLayer.quote.QuoteEntity;
import com.mylvy.reflectoflow.DataLayer.quote.QuoteLine;
import com.mylvy.reflectoflow.DataLayer.quote.QuoteLineRepository;
import com.mylvy.reflectoflow.DataLayer.quote.QuoteRepository;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.QuoteDetailsResponseDTO;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.QuoteOutcomeResponseDTO;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.QuoteOutcomeStatus;
import java.util.List;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

@Service
public class QuoteOutcomeLookupImpl implements QuoteOutcomeLookup {

    private final QuoteRepository quoteRepository;
    private final QuoteCalculationFailureRepository failureRepository;
    private final QuoteLineRepository quoteLineRepository;

    public QuoteOutcomeLookupImpl(
            QuoteRepository quoteRepository,
            QuoteCalculationFailureRepository failureRepository,
            QuoteLineRepository quoteLineRepository
    ) {
        this.quoteRepository = quoteRepository;
        this.failureRepository = failureRepository;
        this.quoteLineRepository = quoteLineRepository;
    }

    @Override
    public Mono<QuoteOutcomeResponseDTO> findQuoteOutcome(int siteEvaluationId) {
        return quoteRepository.findBySiteEvaluationId(siteEvaluationId)
                .flatMap(quote -> {
                    // US-18: a quote the Client accepted, or that expired, was still sent
                    if (quote.getStatus() != null
                            && ClientQuoteServiceImpl.VISIBLE_TO_CLIENT.contains(quote.getStatus())) {
                        return Mono.just(toSentOutcome(quote));
                    }

                    if (!"DRAFT".equals(quote.getStatus())) {
                        return Mono.just(new QuoteOutcomeResponseDTO(
                                QuoteOutcomeStatus.UNKNOWN,
                                null,
                                null,
                                null,
                                null,
                                null
                        ));
                    }

                    return quoteLineRepository.findAllByQuoteId(quote.getId())
                            .map(this::toLineItem)
                            .collectList()
                            .map(lines -> toOutcome(quote, lines));
                })
                .switchIfEmpty(Mono.defer(() ->
                        failureRepository.findById(siteEvaluationId)
                                .map(this::toFailureOutcome)
                                .defaultIfEmpty(new QuoteOutcomeResponseDTO(
                                        QuoteOutcomeStatus.UNKNOWN,
                                        null,
                                        null,
                                        null,
                                        null,
                                        null
                                ))
                ));
    }

    private QuoteDetailsResponseDTO.LineItem toLineItem(QuoteLine line) {
        return new QuoteDetailsResponseDTO.LineItem(
                line.getFilmType(),
                line.getAreaSqm(),
                "m²",
                line.getPricePerSqm(),
                line.getLineTotal()
        );
    }

    private QuoteOutcomeResponseDTO toOutcome(
            QuoteEntity quote,
            List<QuoteDetailsResponseDTO.LineItem> lines
    ) {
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
                quote.getHourlyRate(),
                lines
        );

        return new QuoteOutcomeResponseDTO(
                QuoteOutcomeStatus.DRAFT_READY,
                details,
                null,
                null,
                null,
                null
        );
    }

    private QuoteOutcomeResponseDTO toSentOutcome(QuoteEntity quote) {
        return new QuoteOutcomeResponseDTO(
                QuoteOutcomeStatus.SENT,
                null,
                null,
                null,
                null,
                new QuoteOutcomeResponseDTO.SentQuote(
                        quote.getId(),
                        quote.getSentAt(),
                        quote.getExpiresAt()
                )
        );
    }

    private QuoteOutcomeResponseDTO toFailureOutcome(QuoteCalculationFailure failure) {
        return new QuoteOutcomeResponseDTO(
                QuoteOutcomeStatus.CALCULATION_FAILED,
                null,
                failure.failureCode(),
                failure.failureDetail(),
                failure.message(),
                null
        );
    }
}