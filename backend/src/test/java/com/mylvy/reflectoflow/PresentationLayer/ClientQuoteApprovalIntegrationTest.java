package com.mylvy.reflectoflow.PresentationLayer;

import com.mylvy.reflectoflow.DomainClientLayer.ClerkInvitationClient;
import com.mylvy.reflectoflow.ProjectTestFixtures;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.mockJwt;
import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.springSecurity;

// US-18 (RFS-19): a signed-in Client approves a sent quote, through the real API and an H2 database.
// The fixture's quote request was sent from client@example.org.
@SpringBootTest
@ActiveProfiles("test")
class ClientQuoteApprovalIntegrationTest {

    private static final int QUOTE = 1801;
    private static final String CLIENT = "user_client_1801";
    private static final String OTHER_CLIENT = "user_client_other";
    private static final String APPROVE = "/api/client/quotes/" + QUOTE + "/approval";
    private static final Instant FUTURE = Instant.parse("2099-01-01T00:00:00Z");
    private static final Instant PAST = Instant.parse("2020-01-01T00:00:00Z");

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
        ProjectTestFixtures.removeQuote(database, QUOTE).block();
        ProjectTestFixtures.seedQuote(database, QUOTE, "request-1801", "Camille Roy").block();
        expiresAt(FUTURE);
        // The same email as the request, written another way: the comparison ignores case
        when(clerk.findVerifiedEmails(CLIENT)).thenReturn(Mono.just(List.of("Client@Example.org")));
        when(clerk.findVerifiedEmails(OTHER_CLIENT)).thenReturn(Mono.just(List.of("someone.else@example.org")));
    }

    @AfterEach
    void cleanUp() {
        ProjectTestFixtures.removeQuote(database, QUOTE).block();
    }

    // AC 1 and AC 2. Fails if the quote does not become ACCEPTED with its answer date, or if no job is created.
    @Test
    void approvingASentQuote_acceptsIt_andCreatesTheInstallationJob() {
        as(CLIENT, Role.CLIENT).post().uri(APPROVE).exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.quoteId").isEqualTo(QUOTE)
                .jsonPath("$.status").isEqualTo("ACCEPTED")
                .jsonPath("$.respondedAt").isNotEmpty();

        assertThat(quoteStatus()).isEqualTo("ACCEPTED");
        assertThat(database.sql("SELECT responded_at FROM quotes WHERE id = " + QUOTE)
                .mapValue(java.time.OffsetDateTime.class).one().block()).isNotNull();
        assertThat(jobCount()).isEqualTo(1);
    }

    // AC 3. Fails if an expired quote can still be approved, or if it does not become EXPIRED.
    @Test
    void approvingAnExpiredQuote_isRefused_andMarksItExpired() {
        expiresAt(PAST);

        as(CLIENT, Role.CLIENT).post().uri(APPROVE).exchange()
                .expectStatus().isEqualTo(410)
                .expectBody().jsonPath("$.code").isEqualTo("clientQuote.expired");

        assertThat(quoteStatus()).isEqualTo("EXPIRED");
        assertThat(jobCount()).isZero();
    }

    // AC 4. Fails if a second approval changes the quote again or creates a second job.
    @Test
    void approvingTwice_changesNothing_theSecondTime() {
        as(CLIENT, Role.CLIENT).post().uri(APPROVE).exchange().expectStatus().isOk();

        as(CLIENT, Role.CLIENT).post().uri(APPROVE).exchange()
                .expectStatus().isEqualTo(409)
                .expectBody().jsonPath("$.code").isEqualTo("clientQuote.notOpen");

        assertThat(quoteStatus()).isEqualTo("ACCEPTED");
        assertThat(jobCount()).isEqualTo(1);
    }

    // AC 5. A job already exists for this quote, so creating it fails. Fails if the quote stays ACCEPTED
    // without its job (the two must be saved together, or not at all).
    @Test
    void whenTheJobCannotBeCreated_theQuoteStaysSent() {
        database.sql("INSERT INTO projects (quote_id, quote_request_id, status) VALUES (:q, :q, 'CREATED')")
                .bind("q", QUOTE).then().block();

        as(CLIENT, Role.CLIENT).post().uri(APPROVE).exchange()
                .expectStatus().isEqualTo(503)
                .expectBody().jsonPath("$.code").isEqualTo("clientQuote.tryLater");

        assertThat(quoteStatus()).isEqualTo("SENT");
        assertThat(database.sql("SELECT responded_at FROM quotes WHERE id = " + QUOTE)
                .map(row -> java.util.Optional.ofNullable(row.get("responded_at"))).one().block()).isEmpty();
    }

    // AC 6. Fails if another Client can read or approve the quote, or if the refusal shows quote data.
    @Test
    void anotherClient_isDenied_andSeesNoQuoteData() {
        as(OTHER_CLIENT, Role.CLIENT).get().uri("/api/client/quotes/" + QUOTE).exchange()
                .expectStatus().isForbidden()
                .expectBody()
                .jsonPath("$.code").isEqualTo("clientQuote.accessDenied")
                .jsonPath("$.totalAmount").doesNotExist()
                .jsonPath("$.lines").doesNotExist();

        as(OTHER_CLIENT, Role.CLIENT).post().uri(APPROVE).exchange().expectStatus().isForbidden();

        assertThat(quoteStatus()).isEqualTo("SENT");
        assertThat(jobCount()).isZero();
    }

    // The owning Client reads the quote; nobody else can, and a draft is never shown
    @Test
    void onlyASignedInClientCanReadTheirSentQuote() {
        String uri = "/api/client/quotes/" + QUOTE;
        client.get().uri(uri).exchange().expectStatus().isUnauthorized();
        as(CLIENT, Role.OWNER).get().uri(uri).exchange().expectStatus().isForbidden();
        as(CLIENT, Role.SUBCONTRACTOR).post().uri(APPROVE).exchange().expectStatus().isForbidden();

        as(CLIENT, Role.CLIENT).get().uri(uri).exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.status").isEqualTo("SENT")
                .jsonPath("$.totalAmount").isEqualTo(114.98)
                .jsonPath("$.expiresAt").isEqualTo(FUTURE.toString());

        database.sql("UPDATE quotes SET status = 'REVIEWED', sent_at = NULL, expires_at = NULL WHERE id = " + QUOTE)
                .then().block();
        as(CLIENT, Role.CLIENT).get().uri(uri).exchange().expectStatus().isNotFound();
    }

    private WebTestClient as(String subject, Role role) {
        return client.mutateWith(mockJwt().jwt(jwt -> jwt.subject(subject))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role.name())));
    }

    private void expiresAt(Instant expiry) {
        database.sql("UPDATE quotes SET sent_at = :sent, expires_at = :expiry WHERE id = :id")
                .bind("sent", expiry.minus(Duration.ofDays(30)))
                .bind("expiry", expiry)
                .bind("id", QUOTE)
                .then().block();
    }

    private String quoteStatus() {
        return database.sql("SELECT status FROM quotes WHERE id = " + QUOTE).mapValue(String.class).one().block();
    }

    private long jobCount() {
        return database.sql("SELECT COUNT(*) FROM projects WHERE quote_id = " + QUOTE)
                .mapValue(Long.class).one().block();
    }
}
