package com.mylvy.reflectoflow.PresentationLayer;

import com.mylvy.reflectoflow.DataLayer.Subcontractor.Subcontractor;
import com.mylvy.reflectoflow.DataLayer.Subcontractor.SubcontractorRepository;
import com.mylvy.reflectoflow.DomainClientLayer.ClerkInvitationClient;
import com.mylvy.reflectoflow.DomainClientLayer.ClerkSubcontractorIdentity;
import com.mylvy.reflectoflow.PresentationLayer.Subcontractor.SubcontractorResponseDTO;
import com.mylvy.reflectoflow.support.SubcontractorTestConfiguration;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import static com.mylvy.reflectoflow.support.SubcontractorTestConfiguration.OWNER_TOKEN;
import static com.mylvy.reflectoflow.support.SubcontractorTestConfiguration.SUBCONTRACTOR_CLERK_USER_ID;
import static com.mylvy.reflectoflow.support.SubcontractorTestConfiguration.SUBCONTRACTOR_TOKEN;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.json.JsonCompareMode.STRICT;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.r2dbc.url=${RFS72_TEST_R2DBC_URL:r2dbc:h2:mem:///subcontractor_test;DB_CLOSE_DELAY=-1;"
                + "DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE}")
@ActiveProfiles("test")
@Import(SubcontractorTestConfiguration.class)
class SubcontractorControllerIntegrationTest {
    private static final String ACCOUNT_LINK_PATH = "/api/subcontractors/me/account-link";
    private static final String VALID_BODY = """
            {"fullName":"Camille Martin","email":"camille@example.com","phone":"5145550100"}
            """;

    @LocalServerPort
    private int port;

    @Autowired
    private DatabaseClient database;

    @Autowired
    private ClerkInvitationClient invitations;

    @Autowired
    private SubcontractorRepository subcontractors;

    @Test
    void signedOutUserCannotCreateSubcontractor() {
        post(null, VALID_BODY).expectStatus().isUnauthorized();
    }

    @Test
    void signedInSubcontractorCannotCreateAnotherSubcontractor() {
        post(SUBCONTRACTOR_TOKEN, VALID_BODY).expectStatus().isForbidden();
    }

    @Test
    void signedInSubcontractorCannotAccessAnOwnerRouteBeforeIdValidation() {
        request(HttpMethod.GET, "/api/subcontractors/invalid-id", SUBCONTRACTOR_TOKEN)
                .expectStatus().isForbidden();
    }

    @Test
    void signedOutUserCannotLinkAnAccount() {
        request(HttpMethod.POST, ACCOUNT_LINK_PATH, null).expectStatus().isUnauthorized();
    }

    @Test
    void theOwnerCannotLinkASubcontractorAccount() {
        request(HttpMethod.POST, ACCOUNT_LINK_PATH, OWNER_TOKEN).expectStatus().isForbidden();
    }

    @Test
    void firstSignInLinksTheMatchingActiveSubcontractorAndRepeatSignInUsesTheLink() {
        var saved = addAsOwner("first-sign-in@example.com");
        assertThat(saved.accountLinked()).isFalse();

        try {
            stubClerkIdentity(saved.id(), " FIRST-SIGN-IN@example.com ");
            expectLinkedOnSignIn(saved.id());
            expectRosterLink(saved.id(), true);

            when(invitations.findSubcontractorIdentity(SUBCONTRACTOR_CLERK_USER_ID)).thenReturn(Mono.empty());
            expectLinkedOnSignIn(saved.id());
        } finally {
            subcontractors.deleteById(saved.id()).block();
        }
    }

    @Test
    void linkDeniesAnInvitationWhenTheVerifiedEmailDoesNotMatch() {
        var saved = addAsOwner("email-mismatch@example.com");
        stubClerkIdentity(saved.id(), "another-account@example.com");

        request(HttpMethod.POST, ACCOUNT_LINK_PATH, SUBCONTRACTOR_TOKEN).expectStatus().isForbidden();
        expectRosterLink(saved.id(), false);
    }

    @Test
    void linkDeniesAnInvitationWhenTheSubcontractorIdDoesNotMatch() {
        var invited = addAsOwner("id-mismatch-invited@example.com");
        var other = addAsOwner("id-mismatch-other@example.com");
        stubClerkIdentity(other.id(), invited.email());

        request(HttpMethod.POST, ACCOUNT_LINK_PATH, SUBCONTRACTOR_TOKEN).expectStatus().isForbidden();
        expectRosterLink(invited.id(), false);
        expectRosterLink(other.id(), false);
    }

    @Test
    void linkDeniesAnAccountWithoutVerifiedInvitationDetails() {
        var saved = addAsOwner("missing-invitation-details@example.com");
        when(invitations.findSubcontractorIdentity(SUBCONTRACTOR_CLERK_USER_ID)).thenReturn(Mono.empty());

        request(HttpMethod.POST, ACCOUNT_LINK_PATH, SUBCONTRACTOR_TOKEN).expectStatus().isForbidden();
        expectRosterLink(saved.id(), false);
    }

    @Test
    void linkNeverReplacesAnotherClerkAccountOnTheRecord() {
        var saved = addAsOwner("already-linked@example.com");
        var record = subcontractors.findById(saved.id()).block();
        assertThat(record).isNotNull();
        subcontractors.save(record.withClerkUserId("user_other_linked_subcontractor")).block();
        stubClerkIdentity(saved.id(), saved.email());

        request(HttpMethod.POST, ACCOUNT_LINK_PATH, SUBCONTRACTOR_TOKEN).expectStatus().isForbidden();
        assertThat(subcontractors.findById(saved.id()).block())
                .extracting(Subcontractor::clerkUserId).isEqualTo("user_other_linked_subcontractor");
    }

    @Test
    void databaseRejectsLinkingTheSameClerkUserIdToTwoRecords() {
        var first = addAsOwner("first-link@example.com");
        var second = addAsOwner("second-link@example.com");
        String clerkUserId = "user_unique_link_test";
        var linked = subcontractors.findById(first.id())
                .flatMap(record -> subcontractors.save(record.withClerkUserId(clerkUserId))).block();
        assertThat(linked).isNotNull();

        StepVerifier.create(subcontractors.findById(second.id())
                        .flatMap(record -> subcontractors.save(record.withClerkUserId(clerkUserId))))
                .expectError(DuplicateKeyException.class)
                .verify();
        expectRosterLink(second.id(), false);
    }

    @Test
    void ownerAddsAnActiveSubcontractorAndSendsAnInvitation() {
        var created = post(OWNER_TOKEN, """
                {"fullName":" Camille O'Neil ","email":"\u00a0CAMILLE@EXAMPLE.COM\u00a0","phone":"(514) 555-0100"}
                """)
                .expectStatus().isCreated()
                .expectBody(SubcontractorResponseDTO.class).returnResult().getResponseBody();
        assertThat(created).isNotNull();
        assertThat(created.id()).isPositive();
        assertThat(created.fullName()).isEqualTo("Camille O'Neil");
        assertThat(created.email()).isEqualTo("camille@example.com");
        assertThat(created.phone()).isEqualTo("5145550100");
        assertThat(created.status()).isEqualTo("ACTIVE");
        assertThat(created.invitationStatus()).hasToString("SENT");

        StepVerifier.create(subcontractors.findById(created.id()))
                .assertNext(saved -> {
                    assertThat(saved.fullName()).isEqualTo("Camille O'Neil");
                    assertThat(saved.active()).isTrue();
                    assertThat(saved.clerkUserId()).isNull();
                    assertThat(saved.clerkInvitationId()).isEqualTo("inv_" + saved.id());
                })
                .verifyComplete();
    }

    @Test
    void invalidContactDetailsReturnOneErrorForEachField() {
        post(OWNER_TOKEN, """
                {"fullName":"  ","email":"missing-domain","phone":"514 55"}
                """)
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.errors.length()").isEqualTo(3)
                .jsonPath("$.errors[?(@.field == 'fullName')].message").exists()
                .jsonPath("$.errors[?(@.field == 'email')].message").exists()
                .jsonPath("$.errors[?(@.field == 'phone')].message").exists();

        var saved = database.sql("SELECT id FROM subcontractors WHERE email = 'missing-domain'")
                .fetch().first().block();
        assertThat(saved).isNull();
    }

    @Test
    void databaseRejectsNonNormalizedEmails() {
        for (String email : List.of("UPPER@example.com", "space@example.com ",
                "newline@example.com\n", "caf\u00e9@example.com", "")) {
            var insert = database.sql("""
                            INSERT INTO subcontractors (full_name, email, phone, active, invitation_status)
                            VALUES ('Camille Martin', :email, '5145550100', TRUE, 'PENDING')
                            """)
                    .bind("email", email)
                    .fetch().rowsUpdated();

            StepVerifier.create(insert).expectError(DataIntegrityViolationException.class).verify();
        }
    }

    @Test
    void ownerCannotInviteAnEmailOnAnInactiveRosterRecord() {
        database.sql("""
                        INSERT INTO subcontractors (full_name, email, phone, active, invitation_status)
                        VALUES ('Camille Martin', 'inactive@example.com', '5145550100', FALSE, 'FAILED')
                        """)
                .then().block();

        post(OWNER_TOKEN, VALID_BODY.replace("camille@example.com", "\u00a0 INACTIVE@EXAMPLE.COM \ufeff"))
                .expectStatus().isEqualTo(409)
                .expectBody()
                .jsonPath("$.errors.length()").isEqualTo(1)
                .jsonPath("$.errors[0].field").isEqualTo("email")
                .jsonPath("$.errors[0].code").isEqualTo("subcontractor.email.duplicate");

        var count = database.sql("""
                        SELECT COUNT(*) FROM subcontractors WHERE email = 'inactive@example.com'
                        """)
                .map((row, metadata) -> row.get(0, Long.class)).one().block();
        assertThat(count).isEqualTo(1L);
    }

    @Test
    void ownerCannotUseAnEmailWithAPendingInvitation() {
        String email = "camille@pending-invitation.example.com";
        expectDuplicateEmail(email);
        assertNoSavedSubcontractor(email);
        verify(invitations, never()).send(eq(email), anyInt(), any(UUID.class));
    }

    @Test
    void ownerCannotAddAnEmailWhenClerkCannotCheckItsAvailability() {
        String email = "camille@lookup-unavailable.example.com";
        post(OWNER_TOKEN, VALID_BODY.replace("camille@example.com", email))
                .expectStatus().isEqualTo(503);

        assertNoSavedSubcontractor(email);
        verify(invitations, never()).send(eq(email), anyInt(), any(UUID.class));
    }

    @Test
    void confirmedClerkConflictDuringInvitationLeavesNoNewRosterRecord() {
        String email = "camille@invited-during-save.example.com";
        expectDuplicateEmail(email);
        assertNoSavedSubcontractor(email);
    }

    @Test
    void invitationFailureLeavesTheSubcontractorActive() {
        String email = "camille@delivery-fails.example.com";
        post(OWNER_TOKEN, VALID_BODY.replace("camille@example.com", email))
                .expectStatus().isCreated()
                .expectBody()
                .jsonPath("$.status").isEqualTo("ACTIVE")
                .jsonPath("$.invitationStatus").isEqualTo("FAILED");

        var saved = database.sql("""
                        SELECT active, invitation_status, clerk_invitation_id FROM subcontractors
                         WHERE email = :email
                        """)
                .bind("email", email)
                .fetch().one().block();
        assertThat(saved).isNotNull()
                .containsEntry("active", true)
                .containsEntry("invitation_status", "FAILED")
                .containsEntry("clerk_invitation_id", null);
    }

    @Test
    void anInvitationStatusWriteFailureLeavesTheSameActiveSubcontractorAvailableForRetry() {
        String email = "status-write-fails@example.com";
        database.sql("""
                ALTER TABLE subcontractors ADD CONSTRAINT test_reject_invitation_status_write
                CHECK (email <> 'status-write-fails@example.com' OR invitation_status = 'PENDING')
                """).then().block();

        try {
            post(OWNER_TOKEN, VALID_BODY.replace("camille@example.com", email))
                    .expectStatus().isCreated()
                    .expectBody()
                    .jsonPath("$.status").isEqualTo("ACTIVE")
                    .jsonPath("$.invitationStatus").isEqualTo("PENDING");

            var saved = database.sql("SELECT active, invitation_status FROM subcontractors WHERE email = :email")
                    .bind("email", email)
                    .fetch().one().block();
            assertThat(saved).isNotNull().containsEntry("active", true).containsEntry("invitation_status", "PENDING");
        } finally {
            database.sql("ALTER TABLE subcontractors DROP CONSTRAINT test_reject_invitation_status_write").then().block();
        }
    }

    @Test
    void ownerCanReopenAFailedInvitationFromTheRetryList() {
        String email = "reopen@delivery-fails.example.com";
        var saved = addAsOwner(email);

        request(HttpMethod.GET, "/api/subcontractors/invitations/to-retry", OWNER_TOKEN)
                .expectStatus().isOk()
                .expectBodyList(SubcontractorResponseDTO.class).contains(saved);

        request(HttpMethod.GET, "/api/subcontractors/" + saved.id(), OWNER_TOKEN)
                .expectStatus().isOk()
                .expectBody(SubcontractorResponseDTO.class).isEqualTo(saved);
    }

    @Test
    void onlyTheOwnerCanViewInvitationStatus() {
        String path = "/api/subcontractors/invitations/to-retry";
        request(HttpMethod.GET, path, null).expectStatus().isUnauthorized();
        request(HttpMethod.GET, path, SUBCONTRACTOR_TOKEN).expectStatus().isForbidden();
    }

    @Test
    void retryingAnInvitationAlreadySentReturnsTheSameRecord() {
        String email = "already-sent@example.com";
        var saved = addAsOwner(email);
        String retryPath = "/api/subcontractors/" + saved.id() + "/invitation/retry";

        request(HttpMethod.POST, retryPath, OWNER_TOKEN)
                .expectStatus().isOk()
                .expectBody(SubcontractorResponseDTO.class).isEqualTo(saved);
        verify(invitations).send(eq(email), eq(saved.id()), any(UUID.class));
        verify(invitations, never()).send(email, saved.id());
    }

    @Test
    void onlyTheOwnerCanRetryAnInvitation() {
        String retryPath = "/api/subcontractors/42/invitation/retry";
        request(HttpMethod.POST, retryPath, null).expectStatus().isUnauthorized();
        request(HttpMethod.POST, retryPath, SUBCONTRACTOR_TOKEN).expectStatus().isForbidden();
    }

    @Test
    void retryRecoversTheInvitationThatClerkCreatedBeforeLosingItsResponse() {
        String email = "recover@response-lost.example.com";
        var saved = addAsOwner(email);
        assertThat(saved.invitationStatus()).hasToString("FAILED");

        request(HttpMethod.POST, "/api/subcontractors/" + saved.id() + "/invitation/retry", OWNER_TOKEN)
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.id").isEqualTo(saved.id())
                .jsonPath("$.status").isEqualTo("ACTIVE")
                .jsonPath("$.invitationStatus").isEqualTo("SENT");

        verify(invitations).send(eq(email), eq(saved.id()), any(UUID.class));
        verify(invitations, never()).send(email, saved.id());
    }

    private SubcontractorResponseDTO addAsOwner(String email) {
        var saved = post(OWNER_TOKEN, VALID_BODY.replace("camille@example.com", email))
                .expectStatus().isCreated()
                .expectBody(SubcontractorResponseDTO.class).returnResult().getResponseBody();
        assertThat(saved).isNotNull();
        return saved;
    }

    private void stubClerkIdentity(int subcontractorId, String verifiedEmail) {
        when(invitations.findSubcontractorIdentity(SUBCONTRACTOR_CLERK_USER_ID))
                .thenReturn(Mono.just(new ClerkSubcontractorIdentity(subcontractorId, List.of(verifiedEmail))));
    }

    private void expectLinkedOnSignIn(int id) {
        request(HttpMethod.POST, ACCOUNT_LINK_PATH, SUBCONTRACTOR_TOKEN)
                .expectStatus().isOk()
                .expectBody()
                .json("""
                        {"id": %d, "accountLinked": true}
                        """.formatted(id), STRICT);
    }

    private void expectRosterLink(int id, boolean accountLinked) {
        request(HttpMethod.GET, "/api/subcontractors/" + id, OWNER_TOKEN)
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.status").isEqualTo("ACTIVE")
                .jsonPath("$.accountLinked").isEqualTo(accountLinked);
    }

    private void expectDuplicateEmail(String email) {
        post(OWNER_TOKEN, VALID_BODY.replace("camille@example.com", email))
                .expectStatus().isEqualTo(409)
                .expectBody()
                .jsonPath("$.errors.length()").isEqualTo(1)
                .jsonPath("$.errors[0].field").isEqualTo("email")
                .jsonPath("$.errors[0].code").isEqualTo("subcontractor.email.duplicate");
    }

    private void assertNoSavedSubcontractor(String email) {
        assertThat(database.sql("SELECT id FROM subcontractors WHERE email = :email")
                .bind("email", email)
                .fetch().first().block()).isNull();
    }

    private WebTestClient.ResponseSpec post(String token, String body) {
        return authorizedRequest(HttpMethod.POST, "/api/subcontractors", token)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(body)
                .exchange();
    }

    private WebTestClient.ResponseSpec request(HttpMethod method, String path, String token) {
        return authorizedRequest(method, path, token).exchange();
    }

    private WebTestClient.RequestBodySpec authorizedRequest(HttpMethod method, String path, String token) {
        return WebTestClient.bindToServer().baseUrl("http://127.0.0.1:" + port).build()
                .method(method).uri(path)
                .headers(headers -> {
                    if (token != null) {
                        headers.setBearerAuth(token);
                    }
                });
    }
}
