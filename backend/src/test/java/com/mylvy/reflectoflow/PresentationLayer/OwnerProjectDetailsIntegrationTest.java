package com.mylvy.reflectoflow.PresentationLayer;

import com.mylvy.reflectoflow.BusinessLayer.ProjectService;
import com.mylvy.reflectoflow.Security.Role;
import com.mylvy.reflectoflow.ProjectTestFixtures;
import java.time.Duration;
import java.util.UUID;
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
    void anOwnerCanReadOnlyCreatedProjectDetails() {
        ProjectTestFixtures.seedQuote(database, 574, "request-574", "Camille Roy").block();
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
    }

    private WebTestClient signedInAs(Role role) {
        return client.mutateWith(mockJwt().authorities(new SimpleGrantedAuthority("ROLE_" + role.name())));
    }
}
