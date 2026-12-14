package com.mylvy.reflectoflow.BusinessLayer;

import com.mylvy.reflectoflow.DataLayer.Subcontractor.Subcontractor;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequest;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.SiteAddress;
import com.mylvy.reflectoflow.Email.EmailMessage;
import com.mylvy.reflectoflow.Email.EmailSender;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.MessageSource;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

@Service
public class SiteEvaluationEmailServiceImpl implements SiteEvaluationEmailService {

    private static final Logger log = LoggerFactory.getLogger(SiteEvaluationEmailServiceImpl.class);
    private static final Locale FRENCH = Locale.CANADA_FRENCH;
    private static final Locale ENGLISH = Locale.CANADA;

    private final EmailSender emailSender;
    private final MessageSource messageSource;
    private final ZoneId businessZone;
    private final String baseUrl;

    public SiteEvaluationEmailServiceImpl(EmailSender emailSender,
                                          MessageSource messageSource,
                                          @Value("${app.time-zone}") String timeZone,
                                          @Value("${app.base-url}") String baseUrl) {
        this.emailSender = emailSender;
        this.messageSource = messageSource;
        this.businessZone = ZoneId.of(timeZone);
        this.baseUrl = baseUrl;
    }

    @Override
    public Mono<Void> sendAssignment(Subcontractor subcontractor, QuoteRequest quoteRequest, Integer siteEvaluationId,
                                     Instant startsAt) {
        return Mono.fromFuture(() -> Mono.defer(() -> emailSender.send(
                                assignmentEmail(subcontractor, quoteRequest, siteEvaluationId, startsAt)))
                        .onErrorResume(error -> {
                            log.error("The assignment email for site evaluation {} was not sent", siteEvaluationId, error);
                            return Mono.empty();
                        })
                        .toFuture(),
                true);
    }

    private EmailMessage assignmentEmail(Subcontractor subcontractor, QuoteRequest quoteRequest, Integer siteEvaluationId,
                                         Instant startsAt) {
        String subject = message("siteEvaluationEmail.subject", FRENCH, subcontractor, quoteRequest, siteEvaluationId, startsAt)
                + " / " + message("siteEvaluationEmail.subject", ENGLISH, subcontractor, quoteRequest, siteEvaluationId, startsAt);
        String body = message("siteEvaluationEmail.body", FRENCH, subcontractor, quoteRequest, siteEvaluationId, startsAt)
                + "\n\n----------\n\n"
                + message("siteEvaluationEmail.body", ENGLISH, subcontractor, quoteRequest, siteEvaluationId, startsAt);
        return new EmailMessage(subcontractor.email(), subject, body);
    }

    private String message(String code, Locale locale, Subcontractor subcontractor, QuoteRequest quoteRequest,
                           Integer siteEvaluationId, Instant startsAt) {
        ZonedDateTime localStart = startsAt.atZone(businessZone);
        Object[] values = {
                subcontractor.fullName(),
                address(quoteRequest.getServiceAddress()),
                DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale).format(localStart),
                DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale).format(localStart),
                baseUrl + "/subcontractor/work/" + siteEvaluationId
        };
        return messageSource.getMessage(code, values, locale);
    }

    private static String address(SiteAddress address) {
        return address.getStreet() + ", " + address.getCity() + ", " + address.getProvince() + " " + address.getPostalCode();
    }
}
