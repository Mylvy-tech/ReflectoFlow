package com.mylvy.reflectoflow.DomainClientLayer;

import com.jayway.jsonpath.JsonPath;
import com.mylvy.reflectoflow.Exceptions.Exceptions.ClerkEmailInUseException;
import com.mylvy.reflectoflow.Exceptions.Exceptions.ClerkInvitationException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.http.client.reactive.MockClientHttpRequest;
import org.springframework.web.reactive.function.client.ClientRequest;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.ExchangeStrategies;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import static org.assertj.core.api.Assertions.assertThat;

class ClerkInvitationClientUnitTest {
    @Test
    void revokesOnlyThePendingInvitationOwnedByTheAttemptWhenTheSendResponseIsLost() {
        UUID attemptId = UUID.randomUUID();
        var revokedPaths = new ArrayList<String>();
        var client = WebClient.builder()
                .exchangeFunction(request -> {
                    if (request.method() == HttpMethod.POST) {
                        revokedPaths.add(request.url().getPath());
                        assertThat(request.headers().getFirst(HttpHeaders.AUTHORIZATION)).isEqualTo("Bearer test-key");
                        return Mono.just(ClientResponse.create(HttpStatus.OK).build());
                    }
                    return Mono.just(json(HttpStatus.OK, """
                            [
                              {"id":"inv_other","email_address":"camille@example.com","status":"pending",
                               "public_metadata":{"subcontractorId":42,"invitationAttemptId":"%s"}},
                              {"id":"inv_accepted","email_address":"camille@example.com","status":"accepted",
                               "public_metadata":{"subcontractorId":42,"invitationAttemptId":"%s"}},
                              {"id":"inv_owned","email_address":"camille@example.com","status":"pending",
                               "public_metadata":{"subcontractorId":42,"invitationAttemptId":"%s"}}
                            ]
                            """.formatted(UUID.randomUUID(), attemptId, attemptId)));
                })
                .build();
        var clerk = new ClerkInvitationClient(client, "test-key");

        StepVerifier.create(clerk.revokePendingInvitation("camille@example.com", 42, attemptId, null))
                .expectNext(true)
                .expectComplete()
                .verify(Duration.ofSeconds(5));
        StepVerifier.create(clerk.revokePendingInvitation("camille@example.com", 42, attemptId, "inv_other"))
                .expectNext(false)
                .expectComplete()
                .verify(Duration.ofSeconds(5));

        assertThat(revokedPaths).containsExactly("/v1/invitations/inv_owned/revoke");
    }

    @Test
    void readsTheInvitationIdAndOnlyVerifiedAddressesFromTheAuthenticatedClerkProfile() {
        var requests = new ArrayList<ClientRequest>();
        var client = WebClient.builder()
                .exchangeFunction(request -> {
                    requests.add(request);
                    return Mono.just(json(HttpStatus.OK, """
                            {"id":"user_42","public_metadata":{"subcontractorId":42},
                             "email_addresses":[
                                 {"email_address":"pending@example.com","verification":{"status":"unverified"}},
                                 {"email_address":"camille@example.com","verification":{"status":"verified"}}
                             ]}
                            """));
                })
                .build();
        var clerk = new ClerkInvitationClient(client, "test-key");

        StepVerifier.create(clerk.findSubcontractorIdentity("user_42"))
                .expectNext(new ClerkSubcontractorIdentity(42, List.of("camille@example.com")))
                .expectComplete()
                .verify(Duration.ofSeconds(5));
        assertThat(requests).singleElement().satisfies(request -> {
            assertThat(request.method()).isEqualTo(HttpMethod.GET);
            assertThat(request.url().getPath()).isEqualTo("/v1/users/user_42");
            assertThat(request.headers().getFirst(HttpHeaders.AUTHORIZATION)).isEqualTo("Bearer test-key");
            assertThat(request.headers().getFirst("Clerk-API-Version")).isEqualTo("2021-02-05");
        });
    }

    // US-18: a Client owns a quote through a verified email. Fails if an unverified address is accepted:
    // anyone could then type someone else's email in their account and read their quote.
    @Test
    void findVerifiedEmailsKeepsOnlyTheVerifiedAddressesOfTheAccount() {
        StepVerifier.create(clerkAnswering(json(HttpStatus.OK, """
                        {"id":"user_client",
                         "email_addresses":[
                             {"email_address":"victim@example.com","verification":{"status":"unverified"}},
                             {"email_address":"client@example.com","verification":{"status":"verified"}}
                         ]}
                        """)).findVerifiedEmails("user_client"))
                .expectNext(List.of("client@example.com"))
                .expectComplete()
                .verify(Duration.ofSeconds(5));
    }

    // US-18: an account that does not exist, or the profile of someone else, owns nothing
    @Test
    void findVerifiedEmailsIsEmptyForAnUnknownOrDifferentAccount() {
        StepVerifier.create(clerkAnswering(ClientResponse.create(HttpStatus.NOT_FOUND).build())
                        .findVerifiedEmails("user_client"))
                .expectNext(List.of())
                .expectComplete()
                .verify(Duration.ofSeconds(5));

        StepVerifier.create(clerkAnswering(json(HttpStatus.OK, """
                        {"id":"user_other",
                         "email_addresses":[
                             {"email_address":"other@example.com","verification":{"status":"verified"}}
                         ]}
                        """)).findVerifiedEmails("user_client"))
                .expectNext(List.of())
                .expectComplete()
                .verify(Duration.ofSeconds(5));
    }

    // US-18: Clerk is down, or the key is missing: an error, never "this Client has no email"
    @Test
    void findVerifiedEmailsFailsWhenClerkCannotAnswer() {
        StepVerifier.create(clerkAnswering(ClientResponse.create(HttpStatus.SERVICE_UNAVAILABLE).build())
                        .findVerifiedEmails("user_client"))
                .expectError(ClerkInvitationException.class)
                .verify(Duration.ofSeconds(5));

        StepVerifier.create(new ClerkInvitationClient(WebClient.create(), "").findVerifiedEmails("user_client"))
                .expectError(ClerkInvitationException.class)
                .verify(Duration.ofSeconds(5));
    }

    private static ClerkInvitationClient clerkAnswering(ClientResponse answer) {
        return new ClerkInvitationClient(
                WebClient.builder().exchangeFunction(request -> Mono.just(answer)).build(), "test-key");
    }

    @Test
    void repeatedAccountLookupFailuresDoNotPauseOwnerEmailChecks() {
        var client = WebClient.builder()
                .exchangeFunction(request -> Mono.just(request.url().getPath().equals("/v1/users/user_42")
                        ? ClientResponse.create(HttpStatus.SERVICE_UNAVAILABLE).build()
                        : json(HttpStatus.OK, """
                                [{"id":"user_existing"}]
                                """)))
                .build();
        var clerk = new ClerkInvitationClient(client, "test-key");

        for (int attempt = 0; attempt < 3; attempt++) {
            StepVerifier.create(clerk.findSubcontractorIdentity("user_42"))
                    .expectError(ClerkInvitationException.class)
                    .verify(Duration.ofSeconds(5));
        }

        StepVerifier.create(clerk.hasEmailInUse("camille@example.com"))
                .expectNext(true)
                .expectComplete()
                .verify(Duration.ofSeconds(5));
    }

    @Test
    void findsAnExistingAccountUsingTheCompleteEmail() {
        var paths = new ArrayList<String>();
        var client = WebClient.builder()
                .exchangeFunction(request -> {
                    paths.add(request.url().getRawPath() + "?" + request.url().getRawQuery());
                    return Mono.just(json(HttpStatus.OK, """
                            [{"id":"user_42"}]
                            """));
                })
                .build();
        var invitations = new ClerkInvitationClient(client, "test-key");

        StepVerifier.create(invitations.hasEmailInUse("camille+crew@example.com"))
                .expectNext(true)
                .expectComplete()
                .verify(Duration.ofSeconds(5));
        assertThat(paths).hasSize(1);
        assertThat(paths.getFirst()).startsWith("/v1/users?email_address=camille%2Bcrew")
                .endsWith("&limit=1");
    }

    @Test
    void findsAPendingInvitationUsingTheCompleteEmail() {
        var invitationQueries = new ArrayList<String>();
        var client = WebClient.builder()
                .exchangeFunction(request -> {
                    if (request.url().getPath().equals("/v1/users")) {
                        return Mono.just(json(HttpStatus.OK, "[]"));
                    }
                    invitationQueries.add(request.url().getRawQuery());
                    return Mono.just(json(HttpStatus.OK, """
                            [{"email_address":"CAMILLE+CREW@EXAMPLE.COM","status":"pending",
                              "public_metadata":{"subcontractorId":"external-hire"}}]
                            """));
                })
                .build();
        var invitations = new ClerkInvitationClient(client, "test-key");

        StepVerifier.create(invitations.hasEmailInUse("camille+crew@example.com"))
                .expectNext(true)
                .expectComplete()
                .verify(Duration.ofSeconds(5));
        assertThat(invitationQueries).hasSize(1).allSatisfy(query -> assertThat(query)
                .contains("status=pending", "email_address=camille%2Bcrew", "limit=1"));
    }

    @Test
    void ignoresInvitationsForOtherEmailsAndRevokedInvitations() {
        var client = WebClient.builder()
                .exchangeFunction(request -> Mono.just(request.url().getPath().equals("/v1/users")
                        ? json(HttpStatus.OK, "[]") : json(HttpStatus.OK, """
                                [{"email_address":"othercamille@example.com","status":"pending"},
                                 {"email_address":"camille@example.com","status":"revoked"}]
                                """)))
                .build();
        var invitations = new ClerkInvitationClient(client, "test-key");

        StepVerifier.create(invitations.hasEmailInUse("camille@example.com"))
                .expectNext(false)
                .expectComplete()
                .verify(Duration.ofSeconds(5));
    }

    @Test
    void recoversAnAcceptedInvitationForTheSavedSubcontractor() {
        String status = "accepted";
        var client = WebClient.builder()
                .exchangeFunction(request -> Mono.just(json(HttpStatus.OK, """
                        [{"id":"inv_other","email_address":"camille@example.com","status":"pending",
                          "public_metadata":{"subcontractorId":18}},
                         {"id":"inv_external","email_address":"camille@example.com","status":"pending",
                          "public_metadata":{"subcontractorId":"external-hire"}},
                         {"id":"inv_text_id","email_address":"camille@example.com","status":"pending",
                          "public_metadata":{"subcontractorId":"42"}},
                         {"id":"inv_fractional_id","email_address":"camille@example.com","status":"pending",
                          "public_metadata":{"subcontractorId":42.5}},
                         {"id":"inv_revoked","email_address":"camille@example.com","status":"revoked",
                          "public_metadata":{"subcontractorId":42}},
                         {"id":"inv_other_address","email_address":"other@example.com","status":"pending",
                          "public_metadata":{"subcontractorId":42}},
                         {"id":"inv_saved","email_address":"CAMILLE@EXAMPLE.COM","status":"%s",
                          "public_metadata":{"subcontractorId":42}}]
                        """.formatted(status))))
                .build();
        var invitations = new ClerkInvitationClient(client, "test-key");

        StepVerifier.create(invitations.findInvitationForSubcontractor("camille@example.com", 42))
                .expectNext("inv_saved")
                .expectComplete()
                .verify(Duration.ofSeconds(5));
    }

    @Test
    void findsTheSavedInvitationOnALaterPageOfTheSameEmail() {
        var expired = """
                {"id":"inv_expired","email_address":"camille@example.com","status":"expired"}
                """;
        var firstPage = "[" + String.join(",", Collections.nCopies(100, expired)) + "]";
        var queries = new ArrayList<String>();
        var client = WebClient.builder()
                .exchangeFunction(request -> {
                    var query = request.url().getQuery();
                    queries.add(query);
                    return Mono.just(json(HttpStatus.OK, query.contains("offset=100") ? """
                            [{"id":"inv_saved","email_address":"camille@example.com","status":"pending",
                              "public_metadata":{"subcontractorId":42}}]
                            """ : firstPage));
                })
                .build();
        var invitations = new ClerkInvitationClient(client, "test-key");

        StepVerifier.create(invitations.findInvitationForSubcontractor("camille@example.com", 42))
                .expectNext("inv_saved")
                .expectComplete()
                .verify(Duration.ofSeconds(5));
        assertThat(queries).containsExactly(
                "email_address=camille@example.com&limit=100&offset=0",
                "email_address=camille@example.com&limit=100&offset=100");
    }

    @Test
    void reportsAnInvalidLookupResponseInsteadOfTreatingTheAddressAsAvailable() {
        var client = WebClient.builder()
                .exchangeFunction(request -> Mono.just(json(HttpStatus.OK,
                        request.url().getPath().equals("/v1/users") ? "[]" : "{}")))
                .build();
        var invitations = new ClerkInvitationClient(client, "test-key");

        StepVerifier.create(invitations.hasEmailInUse("camille@example.com"))
                .expectError(ClerkInvitationException.class)
                .verify(Duration.ofSeconds(5));
    }

    @Test
    void reportsAConfirmedEmailConflictWhenClerkRejectsTheInvitation() {
        int status = 422;
        String code = "form_identifier_exists";
        var client = WebClient.builder()
                .exchangeFunction(request -> Mono.just(json(HttpStatus.valueOf(status),
                        """
                        {"errors":[{"code":"%s","message":"private Clerk details"}]}
                        """.formatted(code))))
                .build();
        var invitations = new ClerkInvitationClient(client, "test-key");

        StepVerifier.create(invitations.send("camille@example.com", 42))
                .expectError(ClerkEmailInUseException.class)
                .verify(Duration.ofSeconds(5));
    }

    @Test
    void sendsTheNextInvitationAsSoonAsClerkRecovers() {
        var calls = new AtomicInteger();
        var client = WebClient.builder()
                .exchangeFunction(request -> Mono.just(calls.incrementAndGet() <= 3
                        ? ClientResponse.create(HttpStatus.SERVICE_UNAVAILABLE).build()
                        : sentInvitation()))
                .build();
        var sender = new ClerkInvitationClient(client, "test-key");

        for (int attempt = 0; attempt < 3; attempt++) {
            StepVerifier.create(sender.send("camille@example.com", 42))
                    .expectErrorMessage("Clerk rejected the invitation (HTTP 503)")
                    .verify(Duration.ofSeconds(5));
        }

        StepVerifier.create(sender.send("another@example.com", 43))
                .expectNext("inv_42")
                .expectComplete()
                .verify(Duration.ofSeconds(5));
        assertThat(calls).hasValue(4);
    }

    @Test
    void rejectedContactsDoNotBlockOtherInvitations() {
        var calls = new AtomicInteger();
        var client = WebClient.builder()
                .exchangeFunction(request -> Mono.just(calls.incrementAndGet() <= 3
                        ? ClientResponse.create(HttpStatus.BAD_REQUEST).body("private rejection details").build()
                        : sentInvitation()))
                .build();
        var sender = new ClerkInvitationClient(client, "test-key");

        for (int attempt = 0; attempt < 3; attempt++) {
            StepVerifier.create(sender.send("camille@example.com", 42))
                    .expectErrorSatisfies(error -> assertThat(error)
                            .isInstanceOf(ClerkInvitationException.class)
                            .hasMessage("Clerk rejected the invitation (HTTP 400)"))
                    .verify(Duration.ofSeconds(5));
        }

        StepVerifier.create(sender.send("another@example.com", 43))
                .expectNext("inv_42")
                .expectComplete()
                .verify(Duration.ofSeconds(5));
        assertThat(calls).hasValue(4);
    }

    @Test
    void reportsAnInvalidResponseWhenClerkReturnsHtml() {
        var client = WebClient.builder()
                .exchangeFunction(request -> Mono.just(ClientResponse.create(HttpStatus.OK)
                        .header(HttpHeaders.CONTENT_TYPE, MediaType.TEXT_HTML_VALUE)
                        .body("<html>Upstream error page</html>")
                        .build()))
                .build();
        var sender = new ClerkInvitationClient(client, "test-key");

        StepVerifier.create(sender.send("camille@example.com", 42))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(ClerkInvitationException.class)
                        .hasMessage("Clerk returned an invalid invitation response"))
                .verify(Duration.ofSeconds(5));
    }

    @Test
    void sendsTheSavedSubcontractorIdInInvitationMetadata() {
        var sent = new AtomicReference<InvitationRequest>();
        WebClient client = WebClient.builder()
                .baseUrl("https://api.clerk.com")
                .exchangeFunction(request -> {
                    var encoded = new MockClientHttpRequest(request.method(), request.url());
                    return request.writeTo(encoded, ExchangeStrategies.withDefaults())
                            .then(Mono.defer(encoded::getBodyAsString))
                            .map(body -> {
                                sent.set(new InvitationRequest(
                                        request.method().name(),
                                        request.url().getPath(),
                                        request.headers().getFirst(HttpHeaders.AUTHORIZATION),
                                        body));
                                return sentInvitation();
                            });
                })
                .build();
        var sender = new ClerkInvitationClient(client, "test-key");

        StepVerifier.create(sender.send("camille@example.com", 42))
                .expectNext("inv_42")
                .expectComplete()
                .verify(Duration.ofSeconds(5));

        assertThat(sent.get().method()).isEqualTo("POST");
        assertThat(sent.get().path()).isEqualTo("/v1/invitations");
        assertThat(sent.get().authorization()).isEqualTo("Bearer test-key");
        assertThat(sent.get().body()).contains(
                "\"email_address\":\"camille@example.com\"",
                "\"ignore_existing\":false");
        assertThat(JsonPath.<Map<String, Object>>read(sent.get().body(), "$.public_metadata"))
                .containsEntry("subcontractorId", 42)
                .containsEntry("role", "SUBCONTRACTOR");
    }

    private static ClientResponse sentInvitation() {
        return json(HttpStatus.OK, """
                {"id":"inv_42","object":"invitation","status":"pending"}
                """);
    }

    private static ClientResponse json(HttpStatus status, String body) {
        return ClientResponse.create(status)
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .body(body)
                .build();
    }

    private record InvitationRequest(String method, String path, String authorization, String body) {
    }
}
