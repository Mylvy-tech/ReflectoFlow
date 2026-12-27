package com.mylvy.reflectoflow.PresentationLayer;

import com.mylvy.reflectoflow.DomainClientLayer.ClerkInvitationClient;
import com.mylvy.reflectoflow.Exceptions.Exceptions.ClerkInvitationException;
import com.mylvy.reflectoflow.Security.Role;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;

import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.mockJwt;
import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.springSecurity;

// US-11 (RFS-27): "My requests" through the real API and an H2 database
@SpringBootTest
@ActiveProfiles("test")
class ClientRequestIntegrationTest {

    private static final String CLIENT = "user_client_1101";
    private static final String URI = "/api/client/requests";

    @Autowired ApplicationContext context;
    @Autowired DatabaseClient database;
    @MockitoBean ClerkInvitationClient clerk;

    private WebTestClient client;

    @BeforeEach
    void setUp() {
        client = WebTestClient.bindToApplicationContext(context)
                .apply(springSecurity())
                .configureClient()
                .responseTimeout(Duration.ofSeconds(15))
                .build();
        removeRequests();
        // The guest typed the same email in two ways
        insertRequest(1101, "guest-old", "lea.us11@example.org", Instant.parse("2026-12-01T15:00:00Z"));
        insertRequest(1102, "guest-new", "Lea.US11@Example.org", Instant.parse("2026-12-20T15:00:00Z"));
        insertRequest(1103, "someone-else", "other.us11@example.org", Instant.parse("2026-12-21T15:00:00Z"));
        when(clerk.findVerifiedEmails(CLIENT)).thenReturn(Mono.just(List.of("LEA.us11@example.org")));
    }

    @AfterEach
    void removeRequests() {
        database.sql("DELETE FROM quote_requests WHERE id BETWEEN 1101 AND 1103").then().block();
    }

    // AC 1. Fails if a guest request is missing, if the order changes, if another person's request is shown,
    // or if the email or phone is sent to the page.
    @Test
    void aClientSeesTheRequestsSentAsAGuest_newestFirst_andOnlyTheirs() {
        as(Role.CLIENT).get().uri(URI).exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.length()").isEqualTo(2)
                .jsonPath("$[0].quoteRequestId").isEqualTo("guest-new")
                .jsonPath("$[0].requestedAt").isEqualTo("2026-12-20T15:00:00Z")
                .jsonPath("$[0].projectType").isEqualTo("RESIDENTIAL")
                .jsonPath("$[0].status").isEqualTo("SUBMITTED")
                .jsonPath("$[0].email").doesNotExist()
                .jsonPath("$[0].phone").doesNotExist()
                .jsonPath("$[1].quoteRequestId").isEqualTo("guest-old");
    }

    // Fails if the Clerk problem is hidden, or if the message is not in the Client's language
    @Test
    void whenClerkIsDown_theAnswerIsTryLater_inFrench() {
        when(clerk.findVerifiedEmails(CLIENT))
                .thenReturn(Mono.error(ClerkInvitationException.temporary("Clerk is down")));

        as(Role.CLIENT).get().uri(URI).header("Accept-Language", "fr").exchange()
                .expectStatus().isEqualTo(503)
                .expectBody()
                .jsonPath("$.code").isEqualTo("clientRequests.tryLater")
                .jsonPath("$.message").isEqualTo(
                        "Vos demandes n’ont pas pu être chargées pour le moment. Veuillez réessayer plus tard.");
    }

    // Fails if a visitor, the Owner or a Subcontractor can use the Client's list
    @Test
    void onlyAClientCanOpenMyRequests() {
        client.get().uri(URI).exchange().expectStatus().isUnauthorized();
        as(Role.OWNER).get().uri(URI).exchange().expectStatus().isForbidden();
        as(Role.SUBCONTRACTOR).get().uri(URI).exchange().expectStatus().isForbidden();
    }

    private WebTestClient as(Role role) {
        return client.mutateWith(mockJwt().jwt(jwt -> jwt.subject(CLIENT))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role.name())));
    }

    private void insertRequest(int id, String requestId, String email, Instant requestedAt) {
        database.sql("""
                INSERT INTO quote_requests (id,quote_request_id,name,email,phone,street,city,province,postal_code,
                    project_type,requested_window_count,requested_at,status)
                VALUES (:id,:requestId,'Lea Roy',:email,'5145551234','123 Main','Montreal',
                    'QC','H1A 1A1','RESIDENTIAL',1,:requestedAt,'SUBMITTED')
                """).bind("id", id).bind("requestId", requestId).bind("email", email)
                .bind("requestedAt", requestedAt).then().block();
    }
}
