package com.mylvy.reflectoflow.BusinessLayer;

import com.mylvy.reflectoflow.DataLayer.quote.QuoteEntity;
import com.mylvy.reflectoflow.DataLayer.quote.QuoteLine;
import com.mylvy.reflectoflow.DataLayer.quote.QuoteLineRepository;
import com.mylvy.reflectoflow.DataLayer.quote.QuoteRepository;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequest;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequestStatus;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.SiteEvaluation;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.SiteEvaluationRepository;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.SiteEvaluationStatus;
import com.mylvy.reflectoflow.MappingLayer.Tracking.TrackingResponseMapper;
import com.mylvy.reflectoflow.PresentationLayer.Tracking.TrackingQuoteLineModel;
import com.mylvy.reflectoflow.PresentationLayer.Tracking.TrackingQuoteModel;
import com.mylvy.reflectoflow.PresentationLayer.Tracking.TrackingResponseModel;
import com.mylvy.reflectoflow.PresentationLayer.Tracking.TrackingStep;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

@Service
public class TrackingProgressServiceImpl implements TrackingProgressService {

    // The only quote status that lets the Visitor see amounts (AC 3). DRAFT and REVIEWED stay hidden (AC 4).

    private final SiteEvaluationRepository siteEvaluationRepository;
    private final QuoteRepository quoteRepository;
    private final QuoteLineRepository quoteLineRepository;
    private final TrackingResponseMapper responseMapper;

    public TrackingProgressServiceImpl(SiteEvaluationRepository siteEvaluationRepository,
                                       QuoteRepository quoteRepository,
                                       QuoteLineRepository quoteLineRepository,
                                       TrackingResponseMapper responseMapper) {
        this.siteEvaluationRepository = siteEvaluationRepository;
        this.quoteRepository = quoteRepository;
        this.quoteLineRepository = quoteLineRepository;
        this.responseMapper = responseMapper;
    }

    // A sent quote with its lines
    record SentQuote(QuoteEntity quote, List<QuoteLine> lines) {
    }

    @Override
    public Mono<TrackingResponseModel> describe(QuoteRequest quoteRequest) {
        // Optional: a request without an evaluation (or without a sent quote) is normal, not an error
        return siteEvaluationRepository.findByQuoteRequestId(quoteRequest.getId())
                .map(Optional::of)
                .defaultIfEmpty(Optional.empty())
                .flatMap(evaluation -> sentQuote(evaluation)
                        .map(quote -> build(quoteRequest, evaluation, quote)));
    }

    // The quote of the evaluation, only if it was sent. The lines of a draft are never read.
    private Mono<Optional<SentQuote>> sentQuote(Optional<SiteEvaluation> evaluation) {
        if (evaluation.isEmpty()) {
            return Mono.just(Optional.empty());
        }
        return quoteRepository.findBySiteEvaluationId(evaluation.get().id())
                // US-18: an accepted or expired quote was sent too, so it stays on the page
                .filter(quote -> ClientQuoteServiceImpl.VISIBLE_TO_CLIENT.contains(quote.getStatus()))
                .flatMap(quote -> quoteLineRepository.findAllByQuoteId(quote.getId())
                        .collectList()
                        .map(lines -> Optional.of(new SentQuote(quote, lines))))
                .defaultIfEmpty(Optional.empty());
    }

    private TrackingResponseModel build(QuoteRequest quoteRequest,
                                        Optional<SiteEvaluation> evaluation,
                                        Optional<SentQuote> quote) {
        TrackingResponseModel model = responseMapper.toResponseModel(quoteRequest);
        model.setStep(step(quoteRequest, evaluation, quote));
        model.setLastChangedAt(lastChangedAt(quoteRequest, evaluation, quote));
        evaluation.ifPresent(found -> {
            model.setEvaluationStartsAt(found.startsAt());
            model.setEvaluationEndsAt(found.endsAt());
        });
        quote.ifPresent(found -> model.setQuote(toQuoteModel(found)));
        return model;
    }

    // AC 1 and AC 4: the furthest step the request has reached
    static TrackingStep step(QuoteRequest quoteRequest,
                             Optional<SiteEvaluation> evaluation,
                             Optional<SentQuote> quote) {
        if (quoteRequest.getStatus() == QuoteRequestStatus.CANCELLED) {
            return TrackingStep.CANCELLED;
        }
        if (quote.isPresent()) {
            return TrackingStep.QUOTE_SENT;
        }
        if (evaluation.isEmpty()) {
            return TrackingStep.RECEIVED;
        }
        return evaluation.get().status() == SiteEvaluationStatus.COMPLETED
                ? TrackingStep.QUOTE_IN_PREPARATION
                : TrackingStep.EVALUATION_SCHEDULED;
    }

    // AC 1: the most recent of the dates we keep. There is no updated_at column, so this compares
    // the request date, when the evaluation was scheduled, when it was finished and when the quote was SENT.
    // Not the quote's created_at: a draft made on Monday and sent on Friday last changed on Friday
    // (review of PR #33).
    static Instant lastChangedAt(QuoteRequest quoteRequest,
                                 Optional<SiteEvaluation> evaluation,
                                 Optional<SentQuote> quote) {
        return Stream.of(
                        quoteRequest.getRequestedAt(),
                        evaluation.map(SiteEvaluation::assignedAt).orElse(null),
                        evaluation.map(SiteEvaluation::completedAt).orElse(null),
                        quote.map(found -> found.quote().getSentAt()).orElse(null))
                .filter(Objects::nonNull)
                .max(Instant::compareTo)
                .orElse(quoteRequest.getRequestedAt());
    }

    private static TrackingQuoteModel toQuoteModel(SentQuote sent) {
        QuoteEntity quote = sent.quote();
        List<TrackingQuoteLineModel> lines = sent.lines().stream()
                .map(line -> new TrackingQuoteLineModel(
                        line.getFilmType(), line.getAreaSqm(), line.getPricePerSqm(), line.getLineTotal()))
                .toList();
        return new TrackingQuoteModel(lines, quote.getLabourAmount(), quote.getSubtotal(),
                quote.getGstAmount(), quote.getQstAmount(), quote.getTotalAmount(),
                quote.getSentAt(), quote.getExpiresAt(), quote.getId(), quote.getStatus());
    }
}
