package com.mylvy.reflectoflow.DomainClientLayer;

import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.reactor.circuitbreaker.operator.CircuitBreakerOperator;
import java.time.Clock;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.TimeoutException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.codec.CodecException;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientRequestException;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.core.publisher.Mono;

@Component
public class ClerkInvitationClient {
    private static final int FAILURE_LIMIT = 3;
    private static final Duration OUTAGE_COOLDOWN = Duration.ofSeconds(30);
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(10);

    private final WebClient client;
    private final String secretKey;
    private final CircuitBreaker circuitBreaker;

    @Autowired
    public ClerkInvitationClient(@Value("${CLERK_SECRET_KEY:}") String secretKey) {
        this(WebClient.create("https://api.clerk.com"), secretKey);
    }

    ClerkInvitationClient(WebClient client, String secretKey) {
        this(client, secretKey, Clock.systemUTC());
    }

    ClerkInvitationClient(WebClient client, String secretKey, Clock clock) {
        this.client = client;
        this.secretKey = secretKey;
        this.circuitBreaker = CircuitBreaker.of("clerkInvitations", CircuitBreakerConfig.custom()
                .clock(clock)
                .slidingWindowSize(FAILURE_LIMIT)
                .minimumNumberOfCalls(FAILURE_LIMIT)
                .failureRateThreshold(100)
                .waitDurationInOpenState(OUTAGE_COOLDOWN)
                .permittedNumberOfCallsInHalfOpenState(1)
                .ignoreException(error -> error instanceof ClerkInvitationException failure
                        && !failure.isTemporaryFailure())
                .build());
    }

    public Mono<String> send(String email, int subcontractorId) {
        if (secretKey.isBlank()) {
            return Mono.error(ClerkInvitationException.permanent("Clerk invitation credentials are missing"));
        }

        return client.post()
                .uri("/v1/invitations")
                .contentType(MediaType.APPLICATION_JSON)
                .headers(headers -> headers.setBearerAuth(secretKey))
                .bodyValue(Map.of(
                        "email_address", email,
                        "public_metadata", Map.of("subcontractorId", subcontractorId)))
                .retrieve()
                .onStatus(status -> !status.is2xxSuccessful(),
                        response -> Mono.just(invitationRejected(response.statusCode())))
                .bodyToMono(ClerkInvitation.class)
                .filter(invitation -> invitation.id() != null && !invitation.id().isBlank())
                .map(ClerkInvitation::id)
                .switchIfEmpty(Mono.error(ClerkInvitationException.temporary("Clerk returned no invitation ID")))
                .timeout(REQUEST_TIMEOUT)
                .onErrorMap(TimeoutException.class,
                        error -> ClerkInvitationException.temporary("Clerk did not respond in time", error))
                .onErrorMap(WebClientRequestException.class,
                        error -> ClerkInvitationException.temporary("Clerk could not be reached", error))
                .onErrorMap(error -> error instanceof CodecException || error instanceof WebClientResponseException,
                        error -> ClerkInvitationException.temporary(
                                "Clerk returned an invalid invitation response", error))
                .transformDeferred(CircuitBreakerOperator.of(circuitBreaker))
                .onErrorMap(CallNotPermittedException.class,
                        error -> ClerkInvitationException.temporary(
                                "Clerk invitations are temporarily unavailable", error));
    }

    private static ClerkInvitationException invitationRejected(HttpStatusCode status) {
        boolean temporaryFailure = status.is5xxServerError()
                || status.isSameCodeAs(HttpStatus.TOO_MANY_REQUESTS)
                || status.isSameCodeAs(HttpStatus.REQUEST_TIMEOUT);
        String message = "Clerk rejected the invitation (HTTP %d)".formatted(status.value());
        return temporaryFailure
                ? ClerkInvitationException.temporary(message)
                : ClerkInvitationException.permanent(message);
    }

    private record ClerkInvitation(String id) {
    }
}
