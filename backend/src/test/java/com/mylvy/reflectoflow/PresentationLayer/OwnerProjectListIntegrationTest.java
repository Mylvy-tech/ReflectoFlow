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

    @AfterEach
    void removeQuoteFixtures() {
        ProjectTestFixtures.removeQuote(database, 571)
                .then(ProjectTestFixtures.removeQuote(database, 572)).block();
    }

    @Test
    void anInstallationJobAppearsInTheOwnersAwaitingSchedulingList() {
        ProjectTestFixtures.seedQuote(database, 571, "request-571", "Sophie Amelin").block();
        ProjectTestFixtures.seedQuote(database, 572, "request-572", "Client with an appointment").block();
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
}
