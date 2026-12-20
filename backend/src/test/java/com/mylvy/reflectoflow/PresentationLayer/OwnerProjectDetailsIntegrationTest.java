package com.mylvy.reflectoflow.PresentationLayer;

import com.mylvy.reflectoflow.BusinessLayer.ProjectService;
import com.mylvy.reflectoflow.Security.Role;
import java.time.Duration;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.test.StepVerifier;

import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.mockJwt;
import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.springSecurity;

@SpringBootTest
@ActiveProfiles("test")
class OwnerProjectDetailsIntegrationTest {
    private static final String URI = "/api/projects/";

    @Autowired ApplicationContext context;
    @Autowired DatabaseClient database;
    @Autowired ProjectService projects;

    private WebTestClient client;

    @BeforeEach
    void setUp() {
        client = WebTestClient.bindToApplicationContext(context)
                .apply(springSecurity())
                .configureClient()
                .responseTimeout(Duration.ofSeconds(15))
                .build();
    }

    @Test
    void anOwnerCanReadOnlyCreatedProjectDetails() {
        seedQuote(574, "request-574", "Camille Roy");
        try {
            StepVerifier.create(projects.createInstallationJob("574", "request-574")).verifyComplete();
            UUID projectId = database.sql("SELECT project_id FROM projects WHERE quote_id = 574")
                    .mapValue(UUID.class).one().block();
            String detailUri = URI + projectId;

            client.get().uri(detailUri).exchange().expectStatus().isUnauthorized();
            signedInAs(Role.CLIENT).get().uri(detailUri).exchange().expectStatus().isForbidden();
            signedInAs(Role.CLIENT).head().uri(detailUri).exchange().expectStatus().isForbidden();
            signedInAs(Role.SUBCONTRACTOR).get().uri(detailUri).exchange().expectStatus().isForbidden();

            signedInAs(Role.OWNER).get().uri(detailUri).exchange().expectStatus().isOk()
                    .expectBody()
                    .jsonPath("$.projectId").isEqualTo(projectId.toString())
                    .jsonPath("$.status").isEqualTo("CREATED")
                    .jsonPath("$.clientName").isEqualTo("Camille Roy")
                    .jsonPath("$.quoteReference").isEqualTo("574")
                    .jsonPath("$.serviceAddress.street").isEqualTo("123 Main")
                    .jsonPath("$.serviceAddress.city").isEqualTo("Montreal")
                    .jsonPath("$.scheduledDate").doesNotExist();

            signedInAs(Role.OWNER).get().uri(URI + UUID.randomUUID()).exchange().expectStatus().isNotFound();
            signedInAs(Role.OWNER).get().uri(URI + "unknown").exchange().expectStatus().isNotFound();

            database.sql("UPDATE projects SET status = 'SCHEDULED' WHERE quote_id = 574").then().block();
            signedInAs(Role.OWNER).get().uri(detailUri).exchange().expectStatus().isNotFound();
        } finally {
            database.sql("DELETE FROM projects WHERE quote_id = 574").then()
                    .then(database.sql("DELETE FROM quotes WHERE id = 574").then())
                    .then(database.sql("DELETE FROM site_evaluations WHERE id = 574").then())
                    .then(database.sql("DELETE FROM subcontractors WHERE id = 574").then())
                    .then(database.sql("DELETE FROM quote_requests WHERE id = 574").then())
                    .block();
        }
    }

    private WebTestClient signedInAs(Role role) {
        return client.mutateWith(mockJwt().authorities(new SimpleGrantedAuthority("ROLE_" + role.name())));
    }

    private void seedQuote(int id, String requestId, String clientName) {
        database.sql("""
                INSERT INTO quote_requests (id,quote_request_id,name,email,phone,street,city,province,postal_code,
                    project_type,requested_window_count,requested_at,status)
                VALUES (:id,:requestId,:clientName,'client@example.org','5145551234','123 Main','Montreal',
                    'QC','H1A 1A1','RESIDENTIAL',1,NOW(),'QUOTED')
                """).bind("id", id).bind("requestId", requestId).bind("clientName", clientName).then().block();
        database.sql("""
                INSERT INTO subcontractors (id,full_name,email,phone,active,invitation_status)
                VALUES (:id,'Alex',:email,'5145551235',TRUE,'PENDING')
                """).bind("id", id).bind("email", "owner-project-" + id + "@example.org").then().block();
        database.sql("""
                INSERT INTO site_evaluations (id,quote_request_id,subcontractor_id,starts_at,ends_at,assigned_at,status)
                VALUES (:id,:id,:id,'2026-01-01 09:00:00','2026-01-01 10:00:00',NOW(),'COMPLETED')
                """).bind("id", id).then().block();
        database.sql("""
                INSERT INTO quotes (id,site_evaluation_id,status,material_amount,labour_amount,subtotal,
                    gst_amount,qst_amount,total_amount,labour_hours,hourly_rate,sent_at,expires_at)
                VALUES (:id,:id,'SENT',60,40,100,5,9.98,114.98,1,40,'2026-01-03 09:00:00','2026-02-03 09:00:00')
                """).bind("id", id).then().block();
    }
}
