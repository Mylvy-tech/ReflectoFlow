package com.mylvy.reflectoflow.Email;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

// Sends the email with Resend's REST API (POST https://api.resend.com/emails).
// WebClient is reactive: nothing waits (no .block()).
public class ResendEmailSender implements EmailSender {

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
                .then();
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
