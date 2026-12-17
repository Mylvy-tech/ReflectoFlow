package com.mylvy.reflectoflow.Email;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.core.publisher.Mono;

// Sends the email with Resend's REST API (POST https://api.resend.com/emails).
// WebClient is reactive: nothing waits (no .block()).
public class ResendEmailSender implements EmailSender {
    private static final Logger log = LoggerFactory.getLogger(ResendEmailSender.class);

    private final WebClient webClient;
    private final String from;

    public ResendEmailSender(WebClient webClient, String from) {
        this.webClient = webClient;
        this.from = from;
    }

    @Override
    public Mono<Void> send(EmailMessage message) {
        return webClient.post()
                .uri("/emails")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(body(message))
                .retrieve()                    // a 4xx or 5xx answer becomes an error
                .toBodilessEntity()
                .timeout(Duration.ofSeconds(10))
                .doOnError(WebClientResponseException.class, error ->
                        log.warn("Resend HTTP {} ({})", error.getStatusCode().value(),
                                rejectionReason(error.getResponseBodyAsString())))
                .then();
    }

    // Resend can include account and recipient addresses in the response. Log only fixed labels.
    static String rejectionReason(String body) {
        String text = body.toLowerCase(Locale.ROOT);
        if (text.contains("only send testing emails")) return "test recipient restriction";
        if (text.contains("domain") && text.contains("not verified")) return "unverified sending domain";
        if (text.contains("restricted_api_key")) return "restricted API key";
        if (text.contains("invalid_api_key")) return "invalid API key";
        if (text.contains("rate_limit_exceeded")) return "rate limit exceeded";
        return "see Resend dashboard logs";
    }

    // The JSON Resend expects: {"from": ..., "to": [...], "subject": ..., "text": ...}
    Map<String, Object> body(EmailMessage message) {
        return Map.of(
                "from", from,
                "to", List.of(message.to()),
                "subject", message.subject(),
                "text", message.text());
    }
}
