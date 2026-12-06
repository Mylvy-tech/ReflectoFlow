package com.mylvy.reflectoflow.DomainClientLayer;

import java.time.Duration;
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

class ClerkInvitationClientTest {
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
                                return ClientResponse.create(HttpStatus.OK)
                                        .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                                        .body("""
                                                {"id":"inv_42","object":"invitation","status":"pending"}
                                                """)
                                        .build();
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

    private record InvitationRequest(String method, String path, String authorization, String body) {
    }
}
