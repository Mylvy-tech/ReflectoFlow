package com.mylvy.reflectoflow.BusinessLayer;

import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequest;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequestRepository;
import com.mylvy.reflectoflow.DataLayer.trackingLink.TrackingLink;
import com.mylvy.reflectoflow.DataLayer.trackingLink.TrackingLinkRepository;
import com.mylvy.reflectoflow.Email.EmailMessage;
import com.mylvy.reflectoflow.Email.EmailSender;
import com.mylvy.reflectoflow.Exceptions.ApplicationExceptions;
import com.mylvy.reflectoflow.MappingLayer.Tracking.TrackingResponseMapper;
import com.mylvy.reflectoflow.PresentationLayer.Tracking.TrackingResponseModel;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.MessageSource;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

@Service
public class TrackingLinkServiceImpl implements TrackingLinkService {

    private static final Logger log = LoggerFactory.getLogger(TrackingLinkServiceImpl.class);

    private final TrackingLinkRepository trackingLinkRepository;
    private final QuoteRequestRepository quoteRequestRepository;
    private final TrackingTokenService tokenService;
    private final EmailSender emailSender;
    private final MessageSource messageSource;
    private final TrackingResponseMapper responseMapper;
    private final String baseUrl;
    private final int validityDays;

    public TrackingLinkServiceImpl(TrackingLinkRepository trackingLinkRepository,
                                   QuoteRequestRepository quoteRequestRepository,
                                   TrackingTokenService tokenService,
                                   EmailSender emailSender,
                                   MessageSource messageSource,
                                   TrackingResponseMapper responseMapper,
                                   @Value("${app.base-url}") String baseUrl,
                                   @Value("${app.tracking.link-validity-days}") int validityDays) {
        this.trackingLinkRepository = trackingLinkRepository;
        this.quoteRequestRepository = quoteRequestRepository;
        this.tokenService = tokenService;
        this.emailSender = emailSender;
        this.messageSource = messageSource;
        this.responseMapper = responseMapper;
        this.baseUrl = baseUrl;
        this.validityDays = validityDays;
    }

    @Override
    public Mono<String> createLink(QuoteRequest quoteRequest) {
        String token = tokenService.newToken();

        Instant now = Instant.now();
        TrackingLink link = new TrackingLink(
                null,
                quoteRequest.getQuoteRequestIdentifier().getQuoteRequestId(),
                tokenService.hash(token),          // only the hash is saved
                now.plus(Duration.ofDays(validityDays)),
                now);

        // No onErrorResume here: if the save fails, the caller must know (review of PR #8)
        return trackingLinkRepository.save(link).thenReturn(token);
    }

    @Override
    public Mono<Void> sendLink(QuoteRequest quoteRequest, String token) {
        String requestId = quoteRequest.getQuoteRequestIdentifier().getQuoteRequestId();

        // defer: any error while writing the email also reaches onErrorResume below
        return Mono.defer(() -> emailSender.send(trackingEmail(quoteRequest, token)))
                // DoD: a failed email is logged and does not cancel the request.
                // The log has the request id, not the email address or the token.
                .onErrorResume(error -> {
                    log.error("The tracking link email for quote request {} was not sent", requestId, error);
                    return Mono.empty();
                });
    }

    @Override
    public Mono<TrackingResponseModel> getTrackedRequest(String token) {
        return trackingLinkRepository.findByTokenHash(tokenService.hash(token))
                .switchIfEmpty(ApplicationExceptions.trackingLinkNotFound())
                .flatMap(link -> link.getExpiresAt().isBefore(Instant.now())
                        ? ApplicationExceptions.<TrackingLink>trackingLinkExpired()
                        : Mono.just(link))
                .flatMap(link -> quoteRequestRepository.findByQuoteRequestIdentifier_QuoteRequestId(link.getQuoteRequestId()))
                .switchIfEmpty(ApplicationExceptions.trackingLinkNotFound())
                // The mapper copies only the reference, date, status and project type (AC 2)
                .map(responseMapper::toResponseModel);
    }

    // The email, in the language the Visitor used on the form
    private EmailMessage trackingEmail(QuoteRequest quoteRequest, String token) {
        Locale locale = Locale.forLanguageTag(quoteRequest.getLanguage());
        String link = baseUrl + "/track/" + token;
        Object[] values = {
                quoteRequest.getName(),
                quoteRequest.getQuoteRequestIdentifier().getQuoteRequestId(),
                link,
                validityDays
        };
        return new EmailMessage(
                quoteRequest.getEmail(),
                messageSource.getMessage("trackingEmail.subject", null, locale),
                messageSource.getMessage("trackingEmail.body", values, locale));
    }
}
