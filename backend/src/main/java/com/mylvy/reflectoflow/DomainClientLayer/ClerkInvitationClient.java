package com.mylvy.reflectoflow.DomainClientLayer;

import java.time.Duration;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

@Component
public class ClerkInvitationClient {
    private final WebClient client;
    private final String secretKey;

    @Autowired
    public ClerkInvitationClient(@Value("${CLERK_SECRET_KEY:}") String secretKey) {
        this(WebClient.create("https://api.clerk.com"), secretKey);
    }

    ClerkInvitationClient(WebClient client, String secretKey) {
        this.client = client;
        this.secretKey = secretKey;
    }

    public Mono<String> send(String email, int subcontractorId) {
        if (secretKey.isBlank()) {
            return Mono.error(new IllegalStateException("Clerk invitation credentials are missing"));
        }

        return client.post()
                .uri("/v1/invitations")
                .contentType(MediaType.APPLICATION_JSON)
                .headers(headers -> headers.setBearerAuth(secretKey))
                .bodyValue(Map.of(
                        "email_address", email,
                        "public_metadata", Map.of("subcontractorId", subcontractorId)))
                .retrieve()
                .bodyToMono(ClerkInvitation.class)
                .filter(invitation -> invitation.id() != null && !invitation.id().isBlank())
                .map(ClerkInvitation::id)
                .switchIfEmpty(Mono.error(new IllegalStateException("Clerk returned no invitation ID")))
                .timeout(Duration.ofSeconds(10));
    }

    private record ClerkInvitation(String id) {
    }
}
