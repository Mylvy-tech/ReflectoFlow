package com.mylvy.reflectoflow.DomainClientLayer;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.mylvy.reflectoflow.Exceptions.Exceptions.ClerkEmailInUseException;
import com.mylvy.reflectoflow.Exceptions.Exceptions.ClerkInvitationException;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.reactor.circuitbreaker.operator.CircuitBreakerOperator;
import java.time.Clock;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeoutException;
import java.util.function.Predicate;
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
    private static final int INVITATION_PAGE_SIZE = 100;
    private static final Duration OUTAGE_COOLDOWN = Duration.ofSeconds(30);
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(10);
    private static final String CLERK_API_VERSION_HEADER = "Clerk-API-Version";
    private static final String CLERK_API_VERSION = "2021-02-05";
    private static final String SUBCONTRACTOR_ID_METADATA = "subcontractorId";
    private static final String INVITATION_ATTEMPT_METADATA = "invitationAttemptId";

    private final WebClient client;
    private final String secretKey;
    private final CircuitBreaker sendCircuitBreaker;
    private final CircuitBreaker lookupCircuitBreaker;
    private final CircuitBreaker accountLookupCircuitBreaker;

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
        this.accountLookupCircuitBreaker = circuitBreaker("clerkAccountLookups", clock);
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
        return listInvitations("/v1/invitations?status=pending&email_address={email}&limit=1", email)
                .map(invitations -> Arrays.stream(invitations).anyMatch(invitation -> invitation.isPendingFor(email)));
    }

    public Mono<String> findInvitationForSubcontractor(String email, int subcontractorId) {
        if (secretKey.isBlank()) {
            return Mono.error(ClerkInvitationException.permanent("Clerk email lookup credentials are missing"));
        }

        var lookup = findInvitationPage(email, 0, invitation -> invitation.isRecoverableFor(email, subcontractorId));
        return protect(lookup, lookupCircuitBreaker, "email lookup");
    }

    public Mono<Boolean> revokePendingInvitation(String email, int subcontractorId, UUID attemptId,
                                                  String expectedInvitationId) {
        if (secretKey.isBlank()) {
            return Mono.error(ClerkInvitationException.permanent("Clerk invitation credentials are missing"));
        }

        var lookup = findInvitationPage(email, 0, invitation -> invitation.isPendingFor(email)
                && invitation.matchesAttempt(subcontractorId, attemptId)
                && (expectedInvitationId == null || expectedInvitationId.equals(invitation.id())));
        return protect(lookup, lookupCircuitBreaker, "email lookup")
                .flatMap(invitationId -> revokeInvitation(invitationId).thenReturn(true))
                .defaultIfEmpty(false);
    }

    private Mono<Void> revokeInvitation(String invitationId) {
        var request = client.post()
                .uri("/v1/invitations/{id}/revoke", invitationId)
                .header(CLERK_API_VERSION_HEADER, CLERK_API_VERSION)
                .headers(headers -> headers.setBearerAuth(secretKey))
                .retrieve()
                .onStatus(status -> !status.is2xxSuccessful(),
                        response -> Mono.just(rejected(response.statusCode(), "invitation revocation")))
                .toBodilessEntity()
                .then();
        return withRequestTimeout(request, "invitation revocation");
    }

    public Mono<ClerkSubcontractorIdentity> findSubcontractorIdentity(String clerkUserId) {
        if (secretKey.isBlank()) {
            return Mono.error(ClerkInvitationException.permanent("Clerk account lookup credentials are missing"));
        }

        var lookup = client.get()
                .uri("/v1/users/{userId}", clerkUserId)
                .header(CLERK_API_VERSION_HEADER, CLERK_API_VERSION)
                .headers(headers -> headers.setBearerAuth(secretKey))
                .retrieve()
                .onStatus(status -> !status.is2xxSuccessful() && !status.isSameCodeAs(HttpStatus.NOT_FOUND),
                        response -> Mono.just(rejected(response.statusCode(), "account lookup")))
                .bodyToMono(ClerkAccountProfile.class)
                .switchIfEmpty(Mono.error(ClerkInvitationException.temporary("Clerk returned no account profile")))
                .filter(profile -> clerkUserId.equals(profile.id()))
                .flatMap(profile -> Mono.justOrEmpty(profile.subcontractorIdentity()))
                .onErrorResume(WebClientResponseException.NotFound.class, error -> Mono.empty());
        return protect(lookup, accountLookupCircuitBreaker, "account lookup");
    }

    private Mono<String> findInvitationPage(String email, int offset, Predicate<ClerkInvitation> matches) {
        return listInvitations("/v1/invitations?email_address={email}&limit={limit}&offset={offset}",
                email, INVITATION_PAGE_SIZE, offset)
                .flatMap(invitations -> {
                    var matchingInvitation = Arrays.stream(invitations)
                            .filter(matches)
                            .findFirst();
                    if (matchingInvitation.isPresent()) {
                        return Mono.just(matchingInvitation.get().requireId());
                    }
                    return invitations.length < INVITATION_PAGE_SIZE
                            ? Mono.empty() : findInvitationPage(email, offset + INVITATION_PAGE_SIZE, matches);
                });
    }

    private Mono<ClerkInvitation[]> listInvitations(String path, Object... uriVariables) {
        return client.get()
                .uri(path, uriVariables)
                .header(CLERK_API_VERSION_HEADER, CLERK_API_VERSION)
                .headers(headers -> headers.setBearerAuth(secretKey))
                .retrieve()
                .onStatus(status -> !status.is2xxSuccessful(),
                        response -> Mono.just(rejected(response.statusCode(), "email lookup")))
                .bodyToMono(ClerkInvitation[].class)
                .switchIfEmpty(Mono.error(invalidLookupResponse()));
    }

    private static ClerkInvitationException invalidLookupResponse() {
        return ClerkInvitationException.temporary("Clerk returned an invalid email lookup response");
    }

    public Mono<String> send(String email, int subcontractorId) {
        return send(email, subcontractorId, UUID.randomUUID());
    }

    public Mono<String> send(String email, int subcontractorId, UUID attemptId) {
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
                        "public_metadata", Map.of(
                                SUBCONTRACTOR_ID_METADATA, subcontractorId,
                                INVITATION_ATTEMPT_METADATA, attemptId.toString(),
                                "role", "SUBCONTRACTOR")))
                .retrieve()
                .onStatus(status -> !status.is2xxSuccessful(), ClerkInvitationClient::invitationRejected)
                .bodyToMono(ClerkInvitation.class)
                .map(ClerkInvitation::requireId)
                .switchIfEmpty(Mono.error(ClerkInvitationException.temporary("Clerk returned no invitation ID")));
        return protect(request, sendCircuitBreaker, "invitation");
    }

    private static <T> Mono<T> protect(Mono<T> operation, CircuitBreaker circuitBreaker, String action) {
        return withRequestTimeout(operation, action)
                .transformDeferred(CircuitBreakerOperator.of(circuitBreaker))
                .onErrorMap(CallNotPermittedException.class,
                        error -> ClerkInvitationException.temporary(
                                "Clerk " + action + "s are temporarily unavailable", error));
    }

    private static <T> Mono<T> withRequestTimeout(Mono<T> operation, String action) {
        return operation.timeout(REQUEST_TIMEOUT)
                .onErrorMap(TimeoutException.class,
                        error -> ClerkInvitationException.temporary("Clerk did not respond in time", error))
                .onErrorMap(WebClientRequestException.class,
                        error -> ClerkInvitationException.temporary("Clerk could not be reached", error))
                .onErrorMap(error -> error instanceof CodecException || error instanceof WebClientResponseException,
                        error -> ClerkInvitationException.temporary(
                                "Clerk returned an invalid " + action + " response", error));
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

    private record ClerkAccountProfile(String id,
                                       @JsonProperty("email_addresses") List<ClerkEmailAddress> emailAddresses,
                                       @JsonProperty("public_metadata") Map<String, Object> metadata) {
        Optional<ClerkSubcontractorIdentity> subcontractorIdentity() {
            if (metadata == null || emailAddresses == null
                    || !(metadata.get(SUBCONTRACTOR_ID_METADATA) instanceof Integer subcontractorId) || subcontractorId <= 0) {
                return Optional.empty();
            }
            var verifiedEmails = emailAddresses.stream()
                    .filter(Objects::nonNull)
                    .filter(ClerkEmailAddress::isVerified)
                    .map(ClerkEmailAddress::emailAddress)
                    .toList();
            return verifiedEmails.isEmpty() ? Optional.empty()
                    : Optional.of(new ClerkSubcontractorIdentity(subcontractorId, verifiedEmails));
        }
    }

    private record ClerkEmailAddress(@JsonProperty("email_address") String emailAddress,
                                     ClerkVerification verification) {
        boolean isVerified() {
            return emailAddress != null && !emailAddress.isBlank()
                    && verification != null && "verified".equals(verification.status());
        }
    }

    private record ClerkVerification(String status) {
    }

    private record ClerkInvitation(String id, @JsonProperty("email_address") String emailAddress, String status,
                                   @JsonProperty("public_metadata") Map<String, Object> metadata) {
        boolean isPendingFor(String email) {
            return matchesEmail(email) && "pending".equals(status);
        }

        boolean isRecoverableFor(String email, int subcontractorId) {
            return matchesEmail(email) && ("pending".equals(status) || "accepted".equals(status))
                    && metadata != null && Objects.equals(metadata.get(SUBCONTRACTOR_ID_METADATA), subcontractorId);
        }

        boolean matchesAttempt(int subcontractorId, UUID attemptId) {
            return metadata != null && Objects.equals(metadata.get(SUBCONTRACTOR_ID_METADATA), subcontractorId)
                    && attemptId.toString().equals(metadata.get(INVITATION_ATTEMPT_METADATA));
        }

        private boolean matchesEmail(String email) {
            if (emailAddress == null || status == null) {
                throw invalidLookupResponse();
            }
            return email.equalsIgnoreCase(emailAddress.strip());
        }

        String requireId() {
            if (id == null || id.isBlank()) {
                throw ClerkInvitationException.temporary("Clerk returned no invitation ID");
            }
            return id;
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
