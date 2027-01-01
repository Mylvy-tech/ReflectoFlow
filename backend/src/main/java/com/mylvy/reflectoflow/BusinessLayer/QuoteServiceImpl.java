package com.mylvy.reflectoflow.BusinessLayer;

import com.mylvy.reflectoflow.BusinessLayer.quotePricing.QuotePricingService;
import com.mylvy.reflectoflow.DataLayer.quote.QuoteEntity;
import com.mylvy.reflectoflow.DataLayer.quote.QuoteLine;
import com.mylvy.reflectoflow.DataLayer.quote.QuoteLineRepository;
import com.mylvy.reflectoflow.DataLayer.quote.QuoteRepository;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequest;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequestRepository;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequestStatus;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.SiteEvaluation;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.SiteEvaluationRepository;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.SiteEvaluationStatus;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.WindowMeasurement;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.WindowMeasurementRepository;
import com.mylvy.reflectoflow.Email.EmailMessage;
import com.mylvy.reflectoflow.Email.EmailSender;
import com.mylvy.reflectoflow.Exceptions.Exceptions.QuoteCalculationException;
import com.mylvy.reflectoflow.Exceptions.Exceptions.ResourceNotFoundException;
import com.mylvy.reflectoflow.PresentationLayer.quotePricing.FilmPriceResponseDTO;
import com.mylvy.reflectoflow.PresentationLayer.quotePricing.LabourRateResponseDTO;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.QuoteBreakdownResponseDTO;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.QuoteDetailsResponseDTO;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.QuoteReview;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.QuoteSummaryResponseDTO;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.text.NumberFormat;
import java.util.List;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.MessageSource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.reactive.TransactionalOperator;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Service
@RequiredArgsConstructor
@Slf4j
public class QuoteServiceImpl implements QuoteService {

    private static final BigDecimal GST_RATE = new BigDecimal("0.0500");
    private static final BigDecimal QST_RATE = new BigDecimal("0.09975");
    private static final BigDecimal CM2_TO_M2 = new BigDecimal("10000");

    private static final int MONEY_SCALE = 2;
    private static final int AREA_SCALE = 8;

    private static final RoundingMode ROUNDING_MODE = RoundingMode.HALF_UP;

    private final SiteEvaluationRepository siteEvaluationRepository;
    private final WindowMeasurementRepository windowMeasurementRepository;
    private final QuoteRepository quoteRepository;
    private final QuoteLineRepository quoteLineRepository;
    private final QuotePricingService quotePricingService;
    private final TransactionalOperator transactionalOperator;
    private final Clock clock;

    private final QuoteRequestRepository requests;
    private final TrackingLinkService tracking;
    private final EmailSender email;
    private final MessageSource messages;

    @Value("${app.base-url}")
    private String baseUrl;

    @Value("${app.quote.validity-days:30}")
    private int validityDays;

    @Value("${app.time-zone}")
    private String timeZone;

    @Override
    public Mono<InstallationMaterials> getInstallationMaterials(int quoteId) {
        return quoteLineRepository.findAllByQuoteId(quoteId).collectList()
                .flatMap(lines -> {
                    var windowIds = lines.stream().map(QuoteLine::getWindowId).distinct().toList();
                    var films = lines.stream().map(QuoteLine::getFilmType).distinct().sorted().toList();
                    return windowMeasurementRepository.findAllById(windowIds)
                            .reduce(0L, (count, window) -> count + window.getQuantity())
                            .map(count -> new InstallationMaterials(count, films));
                });
    }

    @Override
    public Mono<QuoteProjectLink> findProjectLink(String quoteId) {
        // RFS-19 calls this during the approval with the internal quote ID (quotes have no public ID).
        return Mono.fromCallable(() -> Integer.valueOf(quoteId))
                .flatMap(quoteRepository::findById)
                .flatMap(quote -> siteEvaluationRepository.findById(quote.getSiteEvaluationId())
                        .map(evaluation -> new QuoteProjectLink(quote.getId(), evaluation.quoteRequestId())));
    }

    @Override
    public Mono<QuoteSummaryResponseDTO> calculateQuote(int siteEvaluationId) {
        return transactionalOperator.transactional(
                quoteRepository.findBySiteEvaluationId(siteEvaluationId)
                        .map(this::toQuoteSummaryResponse)
                        .switchIfEmpty(Mono.defer(() ->
                                siteEvaluationRepository.findById(siteEvaluationId)
                                        .switchIfEmpty(Mono.error(
                                                new IllegalArgumentException(
                                                        "Site evaluation not found"
                                                )
                                        ))
                                        .flatMap(this::calculateAndSaveQuote)
                        ))
        );
    }



    private Mono<QuoteSummaryResponseDTO> calculateAndSaveQuote(
            SiteEvaluation evaluation) {

        // Programming error, not a pricing problem: stays a plain exception
        if (evaluation.status() != SiteEvaluationStatus.COMPLETED) {
            return Mono.error(new IllegalStateException(
                    "A quote can only be calculated for a completed site evaluation."
            ));
        }

        if (evaluation.expectedWorkHours() == null
                || evaluation.expectedWorkHours().compareTo(BigDecimal.ZERO) <= 0) {

            return Mono.error(new QuoteCalculationException(
                    "INVALID_WORK_HOURS",
                    null,
                    "The site evaluation must have valid estimated work hours."
            ));
        }

        return windowMeasurementRepository
                .findAllBySiteEvaluationIdOrderById(evaluation.id())
                .collectList()
                .filter(windows -> !windows.isEmpty())
                .switchIfEmpty(Mono.error(new QuoteCalculationException(
                        "NO_WINDOW_MEASUREMENTS",
                        null,
                        "The site evaluation has no window measurements."
                )))
                .flatMap(windows -> calculateAmounts(evaluation, windows));
    }

    private Mono<QuoteSummaryResponseDTO> calculateAmounts(
            SiteEvaluation evaluation,
            List<WindowMeasurement> windows) {

        Mono<LabourRateResponseDTO> labourRateMono =
// missing labour rate
                quotePricingService.getLabourRate()
                        .switchIfEmpty(Mono.error(new QuoteCalculationException(
                                "MISSING_LABOUR_RATE", null, "No labour rate is configured."
                        )));
        return Flux.fromIterable(windows)
                .concatMap(this::calculateQuoteLine)
                .collectList()
                .zipWith(labourRateMono)
                .flatMap(tuple -> {

                    List<QuoteLine> quoteLines = tuple.getT1();
                    LabourRateResponseDTO labourRate = tuple.getT2();

                    BigDecimal materialAmount = quoteLines.stream()
                            .map(QuoteLine::getLineTotal)
                            .reduce(BigDecimal.ZERO, BigDecimal::add)
                            .setScale(MONEY_SCALE, ROUNDING_MODE);

                    BigDecimal labourHours = evaluation.expectedWorkHours();

                    BigDecimal hourlyRate = labourRate.getHourlyRate();

                    BigDecimal labourAmount = labourHours
                            .multiply(hourlyRate)
                            .setScale(MONEY_SCALE, ROUNDING_MODE);

                    BigDecimal subtotal = materialAmount
                            .add(labourAmount)
                            .setScale(MONEY_SCALE, ROUNDING_MODE);

                    BigDecimal gstAmount = subtotal
                            .multiply(GST_RATE)
                            .setScale(MONEY_SCALE, ROUNDING_MODE);

                    BigDecimal qstAmount = subtotal
                            .multiply(QST_RATE)
                            .setScale(MONEY_SCALE, ROUNDING_MODE);

                    BigDecimal totalAmount = subtotal
                            .add(gstAmount)
                            .add(qstAmount)
                            .setScale(MONEY_SCALE, ROUNDING_MODE);

                    QuoteEntity quote = new QuoteEntity(
                            null,
                            evaluation.id(),
                            "DRAFT",
                            materialAmount,
                            labourAmount,
                            subtotal,
                            GST_RATE,
                            gstAmount,
                            QST_RATE,
                            qstAmount,
                            totalAmount,
                            labourHours,
                            hourlyRate,
                            Instant.now(clock),
                            null,   // sentAt: a draft is not sent yet (US-28)
                            null,   // expiresAt: set when the quote is sent (US-17)
                            null    // respondedAt: set when the Client approves (US-18)
                    );

                    return quoteRepository.save(quote)
                            .flatMap(savedQuote -> {

                                quoteLines.forEach(line ->
                                        line.setQuoteId(savedQuote.getId()));

                                return quoteLineRepository.saveAll(quoteLines)
                                        .then(Mono.just(
                                                toQuoteSummaryResponse(savedQuote)
                                        ));
                            });
                });
    }

    private Mono<QuoteLine> calculateQuoteLine(WindowMeasurement window) {

        if (window.getWidth() == null
                || window.getHeight() == null
                || window.getWidth().compareTo(BigDecimal.ZERO) <= 0
                || window.getHeight().compareTo(BigDecimal.ZERO) <= 0
                || window.getQuantity() <= 0
                || window.getRecommendedFilm() == null) {

            return Mono.error(new QuoteCalculationException(
                    "INVALID_WINDOW_MEASUREMENT",
                    String.valueOf(window.getId()),
                    "Invalid window measurement: " + window.getId()
            ));
        }

        String filmType = window.getRecommendedFilm().name();

        // The film type goes in "detail" so the screen can name the missing price
        return quotePricingService.getFilmPrice(filmType)
                .switchIfEmpty(Mono.error(new QuoteCalculationException(
                        "MISSING_FILM_PRICE",
                        filmType,
                        "No configured price for film type: " + filmType
                )))
                .map(filmPrice -> createQuoteLine(window, filmPrice));
    }

    private QuoteLine createQuoteLine(
            WindowMeasurement window,
            FilmPriceResponseDTO filmPrice) {

        BigDecimal areaSqm = window.getWidth()
                .multiply(window.getHeight())
                .multiply(BigDecimal.valueOf(window.getQuantity()))
                .divide(CM2_TO_M2, AREA_SCALE, ROUNDING_MODE);

        BigDecimal pricePerSqm = filmPrice.getPricePerSqm();

        BigDecimal lineTotal = areaSqm
                .multiply(pricePerSqm)
                .setScale(MONEY_SCALE, ROUNDING_MODE);

        return new QuoteLine(
                null,
                null,
                window.getId(),
                filmPrice.getFilmType(),
                areaSqm,
                pricePerSqm,
                lineTotal
        );
    }

    private QuoteSummaryResponseDTO toQuoteSummaryResponse(QuoteEntity entity) {
        return new QuoteSummaryResponseDTO(
                entity.getId(),
                entity.getTotalAmount(),
                entity.getStatus()
        );
    }

    @Override
    public Mono<QuoteReview> review(int id, String subject) {
        return quoteRepository.findAssigned(id, subject).flatMap(this::details)
                .switchIfEmpty(Mono.error(() -> new ResponseStatusException(HttpStatus.NOT_FOUND)));
    }

    private record SavedQuote(QuoteReview review, QuoteRequest request, String token) {}

    @Override
    public Mono<QuoteReview> send(int id, String subject) {
        Instant sentAt = clock.instant();
        Instant expiresAt = sentAt.plus(Duration.ofDays(validityDays));
        return quoteRepository.markSent(id, subject, sentAt, expiresAt)
                .flatMap(count -> quoteRepository.findAssigned(id, subject)
                        .switchIfEmpty(Mono.error(() -> new ResponseStatusException(HttpStatus.NOT_FOUND)))
                        .flatMap(quote -> details(quote).flatMap(review -> {
                            if (count == 0) {
                                var duplicate = new QuoteReview(review.details(), review.expiresAt(),
                                        review.lines(), true, false);
                                return Mono.just(new SavedQuote(duplicate, null, null));
                            }
                            return saveRequestAndLink(quote, review);
                        })))
                .as(transactionalOperator::transactional)
                .flatMap(this::notifyClient);
    }

    private Mono<SavedQuote> saveRequestAndLink(QuoteEntity quote, QuoteReview review) {
        return siteEvaluationRepository.findById(quote.getSiteEvaluationId())
                .flatMap(evaluation -> requests.findById(evaluation.quoteRequestId()))
                .switchIfEmpty(Mono.error(() -> new IllegalStateException("Missing quote request")))
                .flatMap(request -> {
                    request.setStatus(QuoteRequestStatus.QUOTED);
                    return requests.save(request);
                })
                .flatMap(request -> tracking.createLink(request)
                        .map(token -> new SavedQuote(review, request, token)));
    }

    private Mono<QuoteReview> notifyClient(SavedQuote saved) {
        QuoteReview review = saved.review();
        if (review.alreadySent()) return Mono.just(review);

        // Only the first send attempts delivery, after the database transaction commits.
        return Mono.defer(() -> email.send(message(saved.request(), review, saved.token())))
                .thenReturn(review)
                .onErrorResume(error -> {
                    log.warn("Quote {} email failed ({})", review.details().getQuoteId(),
                            error.getClass().getSimpleName());
                    return Mono.just(new QuoteReview(review.details(), review.expiresAt(), review.lines(), false, true));
                });
    }

    private EmailMessage message(QuoteRequest request, QuoteReview review, String token) {
        Locale locale = "en".equals(request.getLanguage()) ? Locale.CANADA : Locale.CANADA_FRENCH;
        String total = NumberFormat.getCurrencyInstance(locale).format(review.details().getTotalAmount());
        String expiry = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.LONG, FormatStyle.SHORT)
                .withLocale(locale).withZone(ZoneId.of(timeZone)).format(review.expiresAt());
        Object[] args = {total, expiry, baseUrl + "/track/" + token};
        return new EmailMessage(request.getEmail(), messages.getMessage("quoteEmail.subject", null, locale),
                messages.getMessage("quoteEmail.body", args, locale));
    }

    @Override
    public Mono<QuoteBreakdownResponseDTO> getProjectQuote(int quoteId) {
        // The persisted Project links to the Quote that was accepted during approval.
        return quoteRepository.findById(quoteId)
                .filter(quote -> quote.getSentAt() != null)
                .flatMap(this::details)
                .map(quote -> new QuoteBreakdownResponseDTO(quote.details(), quote.lines()))
                .switchIfEmpty(Mono.error(() -> new ResourceNotFoundException("Quote not found: " + quoteId)));
    }

    private Mono<QuoteReview> details(QuoteEntity quote) {
        return quoteLineRepository.findAllByQuoteId(quote.getId())
                .map(line -> new QuoteReview.Line(line.getFilmType(), line.getAreaSqm(),
                        line.getPricePerSqm(), line.getLineTotal()))
                .collectList()
                .map(items -> new QuoteReview(QuoteDetailsResponseDTO.from(quote), quote.getExpiresAt(), items));
    }
}
