package com.mylvy.reflectoflow.PresentationLayer;

import com.mylvy.reflectoflow.BusinessLayer.ProjectService;
import com.mylvy.reflectoflow.DataLayer.appointment.Appointment;
import com.mylvy.reflectoflow.DataLayer.appointment.InstallationSlot;
import com.mylvy.reflectoflow.DataLayer.quote.QuoteLine;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.QuoteFilmType;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.WindowMeasurement;
import com.mylvy.reflectoflow.Security.Role;
import com.mylvy.reflectoflow.ProjectTestFixtures;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.data.r2dbc.core.R2dbcEntityTemplate;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;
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
    @Autowired R2dbcEntityTemplate entities;

    private Appointment appointment;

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
        StepVerifier.create(projects.findInstallationJob(572).flatMap(job -> projects.markScheduled(job.id())))
                .expectNext(true).verifyComplete();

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
    void scheduledProjectsUseTheInstallationDateAndOnlyQuotedWindows() {
        String scheduled = "/api/projects?status=SCHEDULED";
        var owner = signedInAs(Role.OWNER);
        StepVerifier.create(ProjectTestFixtures.seedQuote(database, 571, "request-571", "Sophie Amelin")
                        .then(ProjectTestFixtures.seedQuote(database, 572, "request-572", "Other client")))
                .verifyComplete();
        var start = Instant.parse("2030-01-11T01:00:00Z");
        var slot = new InstallationSlot(start, start.plusSeconds(3600));
        StepVerifier.create(projects.createInstallationJob("571", "request-571")
                        .then(projects.createInstallationJob("572", "request-572"))
                        .then(projects.findInstallationJob(571))
                        .flatMap(job -> entities.insert(Appointment.scheduleInstallation(job.id(), slot))))
                .consumeNextWith(saved -> appointment = saved)
                .verifyComplete();

        try {
            verifyScheduledProject(owner, scheduled, appointment.projectId());
        } finally {
            StepVerifier.create(entities.delete(appointment).then()).verifyComplete();
        }
    }

    private void verifyScheduledProject(WebTestClient owner, String scheduled, int id) {
        String details = "/api/projects/" + id;
        String job = "$[?(@.projectId == " + id + ")]";
        owner.get().uri(scheduled).exchange().expectStatus().isOk().expectBody().jsonPath(job).isEmpty();
        StepVerifier.create(quotedWindow(2, QuoteFilmType.SOLAR)
                        .then(quotedWindow(1, QuoteFilmType.SOLAR))
                        .then(quotedWindow(3, QuoteFilmType.PRIVACY))
                        .then(entities.insert(window(8)))
                        .then(projects.markScheduled(id)))
                .expectNext(true).verifyComplete();

        owner.get().uri(scheduled).exchange().expectStatus().isOk().expectBody()
                .jsonPath(job + ".projectId").isEqualTo(List.of(id))
                .jsonPath(job + ".status").isEqualTo("SCHEDULED")
                .jsonPath(job + ".clientName").isEqualTo("Sophie Amelin")
                .jsonPath(job + ".serviceAddress.street").isEqualTo("123 Main")
                .jsonPath(job + ".scheduledDate").isEqualTo("2030-01-10")
                .jsonPath(job + ".startsAt").isEqualTo(appointment.startsAt().toString())
                .jsonPath(job + ".endsAt").isEqualTo(appointment.endsAt().toString())
                .jsonPath(job + ".timeZone").isEqualTo("America/Toronto");
        owner.get().uri(details + "?status=CREATED").exchange().expectStatus().isOk()
                .expectBody().jsonPath("$.status").isEqualTo("SCHEDULED");
        owner.get().uri(details).exchange().expectStatus().isOk().expectBody()
                .jsonPath("$.scheduledDate").isEqualTo("2030-01-10")
                .jsonPath("$.startsAt").isEqualTo(appointment.startsAt().toString())
                .jsonPath("$.endsAt").isEqualTo(appointment.endsAt().toString())
                .jsonPath("$.timeZone").isEqualTo("America/Toronto")
                .jsonPath("$.serviceAddress.city").isEqualTo("Montreal")
                .jsonPath("$.windowCount").isEqualTo(6)
                .jsonPath("$.filmTypes.length()").isEqualTo(2)
                .jsonPath("$.filmTypes[0]").isEqualTo("PRIVACY")
                .jsonPath("$.filmTypes[1]").isEqualTo("SOLAR");
    }

    private WindowMeasurement window(int quantity) {
        return new WindowMeasurement(null, 571, null, BigDecimal.valueOf(100), BigDecimal.valueOf(100),
                quantity, null, QuoteFilmType.SOLAR, null, null);
    }

    private Mono<QuoteLine> quotedWindow(int quantity, QuoteFilmType film) {
        return entities.insert(window(quantity))
                .flatMap(saved -> entities.insert(new QuoteLine(null, 571, saved.getId(), film.name(),
                        BigDecimal.valueOf(quantity), BigDecimal.valueOf(30), BigDecimal.valueOf(30L * quantity))));
    }

    @Test
    void scheduledListAndDetailsRequireOwnerAccess() {
        for (String path : new String[]{"/api/projects?status=SCHEDULED", "/api/projects/1?status=SCHEDULED"}) {
            client.get().uri(path).exchange().expectStatus().isUnauthorized();
            signedInAs(Role.CLIENT).get().uri(path).exchange().expectStatus().isForbidden();
            signedInAs(Role.SUBCONTRACTOR).get().uri(path).exchange().expectStatus().isForbidden();
        }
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
