package com.mylvy.reflectoflow.PresentationLayer.Authorization;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.reactive.server.WebTestClient;

import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.springSecurity;
import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.mockJwt;

@SpringBootTest
@ActiveProfiles("test")
class AuthControllerTest {

    @Autowired
    private ApplicationContext context;

    private WebTestClient webTestClient;

    @BeforeEach
    void setUp() {
        webTestClient = WebTestClient
                .bindToApplicationContext(context)
                .apply(springSecurity())
                .build();
    }

    private WebTestClient authenticatedAs(String role) {
        return webTestClient.mutateWith(
                mockJwt()
                        .jwt(jwt -> jwt
                                .subject("user_test_123")
                                .claim("role", role))
                        .authorities(
                                new SimpleGrantedAuthority("ROLE_" + role)
                        )
        );
    }

    @Test
    void currentUser_owner_returnsCorrectAccount() {
        authenticatedAs("OWNER")
                .get()
                .uri("/api/auth/me")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.userId").isEqualTo("user_test_123")
                .jsonPath("$.role").isEqualTo("OWNER");
    }

    @Test
    void currentUser_client_returnsCorrectAccount() {
        authenticatedAs("CLIENT")
                .get()
                .uri("/api/auth/me")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.userId").isEqualTo("user_test_123")
                .jsonPath("$.role").isEqualTo("CLIENT");
    }

    @Test
    void currentUser_subcontractor_returnsCorrectAccount() {
        authenticatedAs("SUBCONTRACTOR")
                .get()
                .uri("/api/auth/me")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.userId").isEqualTo("user_test_123")
                .jsonPath("$.role").isEqualTo("SUBCONTRACTOR");
    }

    @Test
    void currentUser_visitor_returns401() {
        webTestClient.get()
                .uri("/api/auth/me")
                .exchange()
                .expectStatus().isUnauthorized();
    }

    // OWNER authorization tests

    @Test
    void owner_canAccessOwnerEndpoint() {
        authenticatedAs("OWNER")
                .get()
                .uri("/api/auth/owner")
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class)
                .isEqualTo("Owner access granted");
    }

    @Test
    void client_cannotAccessOwnerEndpoint() {
        authenticatedAs("CLIENT")
                .get()
                .uri("/api/auth/owner")
                .exchange()
                .expectStatus().isForbidden();
    }

    @Test
    void subcontractor_cannotAccessOwnerEndpoint() {
        authenticatedAs("SUBCONTRACTOR")
                .get()
                .uri("/api/auth/owner")
                .exchange()
                .expectStatus().isForbidden();
    }

    @Test
    void visitor_cannotAccessOwnerEndpoint() {
        webTestClient.get()
                .uri("/api/auth/owner")
                .exchange()
                .expectStatus().isUnauthorized();
    }

    @Test
    void client_canAccessClientEndpoint() {
        authenticatedAs("CLIENT")
                .get()
                .uri("/api/auth/client")
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class)
                .isEqualTo("Client access granted");
    }

    @Test
    void owner_cannotAccessClientEndpoint() {
        authenticatedAs("OWNER")
                .get()
                .uri("/api/auth/client")
                .exchange()
                .expectStatus().isForbidden();
    }

    @Test
    void subcontractor_cannotAccessClientEndpoint() {
        authenticatedAs("SUBCONTRACTOR")
                .get()
                .uri("/api/auth/client")
                .exchange()
                .expectStatus().isForbidden();
    }

    @Test
    void visitor_cannotAccessClientEndpoint() {
        webTestClient.get()
                .uri("/api/auth/client")
                .exchange()
                .expectStatus().isUnauthorized();
    }

    @Test
    void subcontractor_canAccessSubcontractorEndpoint() {
        authenticatedAs("SUBCONTRACTOR")
                .get()
                .uri("/api/auth/subcontractor")
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class)
                .isEqualTo("Subcontractor access granted");
    }

    @Test
    void owner_cannotAccessSubcontractorEndpoint() {
        authenticatedAs("OWNER")
                .get()
                .uri("/api/auth/subcontractor")
                .exchange()
                .expectStatus().isForbidden();
    }

    @Test
    void client_cannotAccessSubcontractorEndpoint() {
        authenticatedAs("CLIENT")
                .get()
                .uri("/api/auth/subcontractor")
                .exchange()
                .expectStatus().isForbidden();
    }

    @Test
    void visitor_cannotAccessSubcontractorEndpoint() {
        webTestClient.get()
                .uri("/api/auth/subcontractor")
                .exchange()
                .expectStatus().isUnauthorized();
    }

    @Test
    void visitor_canAccessVisitorEndpoint() {
        webTestClient.get()
                .uri("/api/auth/visitor")
                .exchange()
                .expectStatus().isOk()
                .expectBody(String.class)
                .isEqualTo("Anonymous access");
    }

    @Test
    void owner_cannotAccessVisitorEndpoint() {
        authenticatedAs("OWNER")
                .get()
                .uri("/api/auth/visitor")
                .exchange()
                .expectStatus().isForbidden();
    }

    @Test
    void client_cannotAccessVisitorEndpoint() {
        authenticatedAs("CLIENT")
                .get()
                .uri("/api/auth/visitor")
                .exchange()
                .expectStatus().isForbidden();
    }

    @Test
    void subcontractor_cannotAccessVisitorEndpoint() {
        authenticatedAs("SUBCONTRACTOR")
                .get()
                .uri("/api/auth/visitor")
                .exchange()
                .expectStatus().isForbidden();
    }
}