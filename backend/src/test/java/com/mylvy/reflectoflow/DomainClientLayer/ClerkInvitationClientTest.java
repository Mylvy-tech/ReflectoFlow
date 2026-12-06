package com.mylvy.reflectoflow.DomainClientLayer;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.http.client.reactive.MockClientHttpRequest;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.ExchangeStrategies;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ClerkInvitationClientTest {
    @Test
    void pausesInvitationsAfterRepeatedServiceFailuresAndResumesAfterTheCooldown() {
        var calls = new AtomicInteger();
        var now = Instant.parse("2026-01-01T00:00:00Z");
        var clock = mock(Clock.class);
        when(clock.instant()).thenReturn(now);
        var client = WebClient.builder()
                .exchangeFunction(request -> Mono.just(calls.incrementAndGet() <= 3
                        ? ClientResponse.create(HttpStatus.SERVICE_UNAVAILABLE).build()
                        : sentInvitation()))
                .build();
        var sender = new ClerkInvitationClient(client, "test-key", clock);

        for (int attempt = 0; attempt < 3; attempt++) {
            StepVerifier.create(sender.send("camille@example.com", 42))
                    .expectErrorMessage("Clerk rejected the invitation (HTTP 503)")
                    .verify(Duration.ofSeconds(5));
        }

        StepVerifier.create(sender.send("another@example.com", 43))
                .expectErrorMessage("Clerk invitations are temporarily unavailable")
                .verify(Duration.ofSeconds(5));
        assertThat(calls).hasValue(3);

        when(clock.instant()).thenReturn(now.plusSeconds(31));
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
                "\"public_metadata\":{\"subcontractorId\":42}");
    }

    private static ClientResponse sentInvitation() {
        return ClientResponse.create(HttpStatus.OK)
                .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .body("""
                        {"id":"inv_42","object":"invitation","status":"pending"}
                        """)
                .build();
    }

    private record InvitationRequest(String method, String path, String authorization, String body) {
    }
}
