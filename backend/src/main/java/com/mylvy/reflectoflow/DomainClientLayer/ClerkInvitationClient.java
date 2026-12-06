package com.mylvy.reflectoflow.DomainClientLayer;

import com.fasterxml.jackson.annotation.JsonProperty;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.reactor.circuitbreaker.operator.CircuitBreakerOperator;
import java.time.Clock;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeoutException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.codec.CodecException;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.ClientResponse;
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
    private final CircuitBreaker sendCircuitBreaker;
    private final CircuitBreaker lookupCircuitBreaker;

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
        this.sendCircuitBreaker = circuitBreaker("clerkInvitations", clock);
        this.lookupCircuitBreaker = circuitBreaker("clerkEmailLookups", clock);
    }

    private static CircuitBreaker circuitBreaker(String name, Clock clock) {
        return CircuitBreaker.of(name, CircuitBreakerConfig.custom()
                .clock(clock)
                .slidingWindowSize(FAILURE_LIMIT)
                .minimumNumberOfCalls(FAILURE_LIMIT)
                .failureRateThreshold(100)
                .waitDurationInOpenState(OUTAGE_COOLDOWN)
                .permittedNumberOfCallsInHalfOpenState(1)
                .ignoreException(error -> error instanceof ClerkEmailInUseException
                        || (error instanceof ClerkInvitationException failure && !failure.isTemporaryFailure()))
                .build());
    }

    public Mono<Boolean> hasEmailInUse(String email) {
        if (secretKey.isBlank()) {
            return Mono.error(ClerkInvitationException.permanent("Clerk email lookup credentials are missing"));
        }

        var lookup = client.get()
                .uri("/v1/users?email_address={email}&limit=1", email)
                .headers(headers -> headers.setBearerAuth(secretKey))
                .retrieve()
                .onStatus(status -> !status.is2xxSuccessful(),
                        response -> Mono.just(rejected(response.statusCode(), "email lookup")))
                .bodyToMono(ClerkUser[].class)
                .switchIfEmpty(Mono.error(invalidLookupResponse()))
                .flatMap(users -> users.length > 0 ? Mono.just(true) : hasPendingInvitation(email));
        return protect(lookup, lookupCircuitBreaker, "email lookup");
    }

    private Mono<Boolean> hasPendingInvitation(String email) {
        return client.get()
                .uri("/v1/invitations?status=pending&email_address={email}&limit=1", email)
                .header("Clerk-API-Version", "2021-02-05")
                .headers(headers -> headers.setBearerAuth(secretKey))
                .retrieve()
                .onStatus(status -> !status.is2xxSuccessful(),
                        response -> Mono.just(rejected(response.statusCode(), "email lookup")))
                .bodyToMono(ClerkInvitation[].class)
                .switchIfEmpty(Mono.error(invalidLookupResponse()))
                .map(invitations -> Arrays.stream(invitations).anyMatch(invitation -> invitation.isPendingFor(email)));
    }

    private static ClerkInvitationException invalidLookupResponse() {
        return ClerkInvitationException.temporary("Clerk returned an invalid email lookup response");
    }

    public Mono<String> send(String email, int subcontractorId) {
        if (secretKey.isBlank()) {
            return Mono.error(ClerkInvitationException.permanent("Clerk invitation credentials are missing"));
        }

        var request = client.post()
                .uri("/v1/invitations")
                .contentType(MediaType.APPLICATION_JSON)
                .headers(headers -> headers.setBearerAuth(secretKey))
                .bodyValue(Map.of(
                        "email_address", email,
                        "ignore_existing", false,
                        "public_metadata", Map.of("subcontractorId", subcontractorId)))
                .retrieve()
                .onStatus(status -> !status.is2xxSuccessful(), ClerkInvitationClient::invitationRejected)
                .bodyToMono(ClerkInvitation.class)
                .filter(invitation -> invitation.id() != null && !invitation.id().isBlank())
                .map(ClerkInvitation::id)
                .switchIfEmpty(Mono.error(ClerkInvitationException.temporary("Clerk returned no invitation ID")));
        return protect(request, sendCircuitBreaker, "invitation");
    }

    private static <T> Mono<T> protect(Mono<T> operation, CircuitBreaker circuitBreaker, String action) {
        return operation.timeout(REQUEST_TIMEOUT)
                .onErrorMap(TimeoutException.class,
                        error -> ClerkInvitationException.temporary("Clerk did not respond in time", error))
                .onErrorMap(WebClientRequestException.class,
                        error -> ClerkInvitationException.temporary("Clerk could not be reached", error))
                .onErrorMap(error -> error instanceof CodecException || error instanceof WebClientResponseException,
                        error -> ClerkInvitationException.temporary(
                                "Clerk returned an invalid " + action + " response", error))
                .transformDeferred(CircuitBreakerOperator.of(circuitBreaker))
                .onErrorMap(CallNotPermittedException.class,
                        error -> ClerkInvitationException.temporary(
                                "Clerk " + action + "s are temporarily unavailable", error));
    }

    private static Mono<? extends Throwable> invitationRejected(ClientResponse response) {
        var status = response.statusCode();
        var rejection = rejected(status, "invitation");
        if (!status.isSameCodeAs(HttpStatus.BAD_REQUEST) && !status.isSameCodeAs(HttpStatus.UNPROCESSABLE_CONTENT)) {
            return Mono.just(rejection);
        }
        return response.bodyToMono(ClerkErrorResponse.class)
                .<Throwable>map(body -> {
                    if (body.errors() != null && body.errors().stream().anyMatch(ClerkError::isEmailConflict)) {
                        return new ClerkEmailInUseException();
                    }
                    return rejection;
                })
                .defaultIfEmpty(rejection)
                .onErrorReturn(rejection);
    }

    private static ClerkInvitationException rejected(HttpStatusCode status, String action) {
        boolean temporaryFailure = status.is5xxServerError()
                || status.isSameCodeAs(HttpStatus.TOO_MANY_REQUESTS)
                || status.isSameCodeAs(HttpStatus.REQUEST_TIMEOUT);
        String message = "Clerk rejected the %s (HTTP %d)".formatted(action, status.value());
        return temporaryFailure
                ? ClerkInvitationException.temporary(message)
                : ClerkInvitationException.permanent(message);
    }

    private record ClerkUser(String id) {
    }

    private record ClerkInvitation(String id, @JsonProperty("email_address") String emailAddress, String status) {
        boolean isPendingFor(String email) {
            if (emailAddress == null || status == null) {
                throw invalidLookupResponse();
            }
            return "pending".equals(status) && email.equalsIgnoreCase(emailAddress.strip());
        }
    }

    private record ClerkErrorResponse(List<ClerkError> errors) {
    }

    private record ClerkError(String code) {
        boolean isEmailConflict() {
            return "duplicate_record".equals(code) || "form_identifier_exists".equals(code);
        }
    }
}
