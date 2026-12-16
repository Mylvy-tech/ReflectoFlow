package com.mylvy.reflectoflow.Email;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.web.reactive.function.client.ClientRequest;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

// No real call to Resend: the WebClient gets a fake "exchange function" that records the request
// and answers with the status we choose.
class ResendEmailSenderTest {

    private static final EmailMessage MESSAGE = new EmailMessage("marie@example.com", "Subject", "Text");

    private final AtomicReference<ClientRequest> sentRequest = new AtomicReference<>();

    @Test
    void rejectionReasonsNeverIncludeProviderSuppliedAddresses() {
        assertThat(ResendEmailSender.rejectionReason(
                "You can only send testing emails to your own email address (private@example.com)"))
                .isEqualTo("test recipient restriction");
        assertThat(ResendEmailSender.rejectionReason("The example.com domain is not verified"))
                .isEqualTo("unverified sending domain");
        assertThat(ResendEmailSender.rejectionReason("Unexpected failure for private@example.com"))
                .isEqualTo("see Resend dashboard logs");
    }

    private ResendEmailSender senderAnswering(HttpStatus status) {
        WebClient webClient = WebClient.builder()
                .baseUrl("https://resend.test")
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer test-key")
                .exchangeFunction(request -> {
                    sentRequest.set(request);
                    return Mono.just(ClientResponse.create(status).build());
                })
                .build();
        return new ResendEmailSender(webClient, "Reflecto Prestige <onboarding@resend.dev>");
    }

    // Fails if the call goes to the wrong address or without the key
    @Test
    void send_postsToTheEmailsEndpoint_withTheKey() {
        StepVerifier.create(senderAnswering(HttpStatus.OK).send(MESSAGE)).verifyComplete();

        ClientRequest request = sentRequest.get();
        assertThat(request.method()).isEqualTo(HttpMethod.POST);
        assertThat(request.url().toString()).isEqualTo("https://resend.test/emails");
        assertThat(request.headers().getFirst(HttpHeaders.AUTHORIZATION)).isEqualTo("Bearer test-key");
    }

    // Fails if a refused email looks like a success (then nothing would be logged)
    @Test
    void send_fails_whenResendRefusesTheEmail() {
        StepVerifier.create(senderAnswering(HttpStatus.UNPROCESSABLE_ENTITY).send(MESSAGE))
                .expectError(WebClientResponseException.class)
                .verify();
    }

    // Fails if a field Resend needs is missing or has the wrong shape ("to" must be a list)
    @Test
    void body_hasTheFieldsResendExpects() {
        assertThat(senderAnswering(HttpStatus.OK).body(MESSAGE))
                .containsEntry("from", "Reflecto Prestige <onboarding@resend.dev>")
                .containsEntry("to", List.of("marie@example.com"))
                .containsEntry("subject", "Subject")
                .containsEntry("text", "Text");
    }
}
