package com.mylvy.reflectoflow.PresentationLayer;

import com.mylvy.reflectoflow.BusinessLayer.ProjectService;
import com.mylvy.reflectoflow.Security.Role;
import com.mylvy.reflectoflow.ProjectTestFixtures;
import java.time.Duration;
import org.junit.jupiter.api.AfterEach;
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

    @AfterEach
    void removeQuoteFixtures() {
        ProjectTestFixtures.removeQuote(database, 574).block();
    }

    @Test
    void createdProjectDetailsIgnoreStaleStatusAndScheduledProjectsRequireAnAppointment() {
        ProjectTestFixtures.seedQuote(database, 574, "request-574", "Camille Roy").block();
        StepVerifier.create(projects.createInstallationJob("574", "request-574")).verifyComplete();
        Integer projectId = database.sql("SELECT id FROM projects WHERE quote_id = 574")
                .mapValue(Integer.class).one().block();
        String detailUri = URI + projectId;

        client.get().uri(detailUri).exchange().expectStatus().isUnauthorized();
        signedInAs(Role.CLIENT).get().uri(detailUri).exchange().expectStatus().isForbidden();
        signedInAs(Role.CLIENT).head().uri(detailUri).exchange().expectStatus().isForbidden();
        signedInAs(Role.SUBCONTRACTOR).get().uri(detailUri).exchange().expectStatus().isForbidden();

        signedInAs(Role.OWNER).get().uri(detailUri).exchange().expectStatus().isOk()
                .expectBody()
                .jsonPath("$.projectId").isEqualTo(projectId)
                .jsonPath("$.status").isEqualTo("CREATED")
                .jsonPath("$.clientName").isEqualTo("Camille Roy")
                .jsonPath("$.quoteReference").isEqualTo("574")
                .jsonPath("$.serviceAddress.street").isEqualTo("123 Main")
                .jsonPath("$.serviceAddress.city").isEqualTo("Montreal")
                .jsonPath("$.scheduledDate").doesNotExist();

        signedInAs(Role.OWNER).get().uri(detailUri + "?status=SCHEDULED").exchange().expectStatus().isOk()
                .expectBody().jsonPath("$.status").isEqualTo("CREATED");

        signedInAs(Role.OWNER).get().uri(URI + Integer.MAX_VALUE).exchange().expectStatus().isNotFound();
        signedInAs(Role.OWNER).get().uri(URI + "unknown").exchange().expectStatus().isNotFound();

        database.sql("UPDATE projects SET status = 'SCHEDULED' WHERE quote_id = 574").then().block();
        signedInAs(Role.OWNER).get().uri(detailUri).exchange().expectStatus().isNotFound();
    }

    private WebTestClient signedInAs(Role role) {
        return client.mutateWith(mockJwt().authorities(new SimpleGrantedAuthority("ROLE_" + role.name())));
    }

    @Test
    void onlyTheOwnerCanReadTheQuoteLinkedToAProject() {
        ProjectTestFixtures.seedQuote(database, 574, "request-574", "Camille Roy").block();
        database.sql("""
                INSERT INTO windows (id, site_evaluation_id, width_cm, height_cm, quantity, film_type)
                VALUES (574, 574, 100, 200, 1, 'PRIVACY')
                """).then().then(database.sql("""
                INSERT INTO quote_lines (quote_id, window_id, film_type, area_sqm, price_per_sqm, line_total)
                VALUES (574, 574, 'PRIVACY', 2, 30, 60)
                """).then()).block();
        StepVerifier.create(projects.createInstallationJob("574", "request-574")).verifyComplete();
        Integer projectId = database.sql("SELECT id FROM projects WHERE quote_id = 574")
                .mapValue(Integer.class).one().block();
        String quoteUri = URI + projectId + "/quote";

        client.get().uri(quoteUri).exchange().expectStatus().isUnauthorized();
        signedInAs(Role.CLIENT).get().uri(quoteUri).exchange().expectStatus().isForbidden();
        signedInAs(Role.SUBCONTRACTOR).get().uri(quoteUri).exchange().expectStatus().isForbidden();
        signedInAs(Role.CLIENT).head().uri(quoteUri).exchange().expectStatus().isForbidden();
        signedInAs(Role.OWNER).get().uri(URI + Integer.MAX_VALUE + "/quote").exchange().expectStatus().isNotFound();
        signedInAs(Role.OWNER).get().uri(URI + "unknown/quote").exchange().expectStatus().isNotFound();

        signedInAs(Role.OWNER).get().uri(quoteUri).exchange().expectStatus().isOk()
                .expectBody()
                .jsonPath("$.details.quoteId").isEqualTo(574)
                .jsonPath("$.lines[0].filmType").isEqualTo("PRIVACY")
                .jsonPath("$.lines[0].lineTotal").isEqualTo(60)
                .jsonPath("$.details.subtotal").isEqualTo(100)
                .jsonPath("$.details.gstAmount").isEqualTo(5)
                .jsonPath("$.details.qstAmount").isEqualTo(9.98)
                .jsonPath("$.details.totalAmount").isEqualTo(114.98)
                .jsonPath("$.alreadySent").doesNotExist()
                .jsonPath("$.emailFailed").doesNotExist();

        database.sql("UPDATE projects SET status = 'SCHEDULED' WHERE quote_id = 574").then().block();
        signedInAs(Role.OWNER).get().uri(quoteUri).exchange().expectStatus().isNotFound();
    }
}
