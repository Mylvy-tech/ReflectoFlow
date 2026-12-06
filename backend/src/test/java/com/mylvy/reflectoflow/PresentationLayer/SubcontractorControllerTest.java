package com.mylvy.reflectoflow.PresentationLayer;

import com.mylvy.reflectoflow.support.SubcontractorTestConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.reactive.server.WebTestClient;

import static com.mylvy.reflectoflow.support.SubcontractorTestConfiguration.OWNER_TOKEN;
import static com.mylvy.reflectoflow.support.SubcontractorTestConfiguration.SUBCONTRACTOR_TOKEN;
import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.r2dbc.url=r2dbc:h2:mem:///subcontractor_test;DB_CLOSE_DELAY=-1;"
                + "DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE")
@ActiveProfiles("test")
@Import(SubcontractorTestConfiguration.class)
class SubcontractorControllerTest {
    private static final String VALID_BODY = """
            {"fullName":"Camille Martin","email":"camille@example.com","phone":"5145550100"}
            """;

    @LocalServerPort
    private int port;

    @Autowired
    private DatabaseClient database;

    @Test
    void signedOutUserCannotCreateSubcontractor() {
        post(null, VALID_BODY).expectStatus().isUnauthorized();
    }

    @Test
    void signedInSubcontractorCannotCreateAnotherSubcontractor() {
        post(SUBCONTRACTOR_TOKEN, VALID_BODY).expectStatus().isForbidden();
    }

    @Test
    void ownerAddsAnActiveSubcontractorAndSendsAnInvitation() {
        post(OWNER_TOKEN, VALID_BODY.replace("camille@example.com", "\u00a0CAMILLE@EXAMPLE.COM\u00a0"))
                .expectStatus().isCreated()
                .expectBody()
                .jsonPath("$.id").isNumber()
                .jsonPath("$.fullName").isEqualTo("Camille Martin")
                .jsonPath("$.email").isEqualTo("camille@example.com")
                .jsonPath("$.phone").isEqualTo("5145550100")
                .jsonPath("$.status").isEqualTo("ACTIVE")
                .jsonPath("$.invitationStatus").isEqualTo("SENT");

        var saved = database.sql("""
                        SELECT id, active, clerk_user_id, clerk_invitation_id
                          FROM subcontractors
                         WHERE email = 'camille@example.com'
                        """)
                .fetch().one().block();
        assertThat(saved).isNotNull().containsEntry("active", true).containsEntry("clerk_user_id", null);
        assertThat(saved.get("clerk_invitation_id")).isEqualTo("inv_" + saved.get("id"));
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

    private WebTestClient.ResponseSpec post(String token, String body) {
        return WebTestClient.bindToServer()
                .baseUrl("http://127.0.0.1:" + port)
                .build()
                .post()
                .uri("/api/subcontractors")
                .headers(headers -> {
                    if (token != null) {
                        headers.setBearerAuth(token);
                    }
                })
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(body)
                .exchange();
    }
}
