package com.mylvy.reflectoflow.PresentationLayer;

import com.mylvy.reflectoflow.BusinessLayer.ProjectService;
import com.mylvy.reflectoflow.Security.Role;
import java.time.Duration;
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
class OwnerProjectListIntegrationTest {
    private static final String URI = "/api/projects?status=CREATED";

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
    void anInstallationJobAppearsInTheOwnersAwaitingSchedulingList() {
        seedQuote(571, "request-571", "Sophie Amelin");
        seedQuote(572, "request-572", "Client with an appointment");
        StepVerifier.create(projects.createInstallationJob("571", "request-572"))
                .expectError(IllegalArgumentException.class)
                .verify();
        signedInAs(Role.OWNER).get().uri(URI).exchange().expectStatus().isOk().expectBody().json("[]");

        StepVerifier.create(projects.createInstallationJob("571", "request-571")).verifyComplete();
        StepVerifier.create(projects.createInstallationJob("572", "request-572")).verifyComplete();
        database.sql("UPDATE projects SET status = 'SCHEDULED' WHERE quote_id = 572").then().block();

        signedInAs(Role.OWNER).get().uri(URI).exchange().expectStatus().isOk()
                .expectBody()
                .jsonPath("$.length()").isEqualTo(1)
                .jsonPath("$[0].projectId").isNotEmpty()
                .jsonPath("$[0].status").isEqualTo("CREATED")
                .jsonPath("$[0].clientName").isEqualTo("Sophie Amelin")
                .jsonPath("$[0].quoteReference").isEqualTo("571")
                .jsonPath("$[0].serviceAddress.street").isEqualTo("123 Main")
                .jsonPath("$[0].serviceAddress.city").isEqualTo("Montreal");
    }

    @Test
    void theOwnerQueueRequiresOwnerAccess() {
        client.get().uri(URI).exchange().expectStatus().isUnauthorized();
        signedInAs(Role.CLIENT).get().uri(URI).exchange().expectStatus().isForbidden();
        signedInAs(Role.CLIENT).head().uri(URI).exchange().expectStatus().isForbidden();
        signedInAs(Role.SUBCONTRACTOR).get().uri(URI).exchange().expectStatus().isForbidden();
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
