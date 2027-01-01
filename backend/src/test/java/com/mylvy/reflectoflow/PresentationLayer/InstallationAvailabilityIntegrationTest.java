package com.mylvy.reflectoflow.PresentationLayer;

import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.mockJwt;
import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.springSecurity;

import com.mylvy.reflectoflow.ProjectTestFixtures;
import com.mylvy.reflectoflow.Security.Role;
import java.time.Duration;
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
import org.springframework.test.web.reactive.server.WebTestClient;

@SpringBootTest
@ActiveProfiles("test")
class InstallationAvailabilityIntegrationTest {

    private static final int BOOKED = 581;
    private static final int NOT_BOOKED = 582;
    private static final int EVALUATION = 583;
    private static final int OTHER_JOB = 584;
    private static final List<Integer> QUOTES = List.of(BOOKED, NOT_BOOKED, EVALUATION, OTHER_JOB);
    private static final int ALICE = 5801;
    private static final int BRUNO_PARTIAL = 5802;
    private static final int CHLOE_EVALUATION = 5803;
    private static final int DAN_INSTALLATION = 5804;
    private static final int EVE_INACTIVE = 5805;
    private static final int FRED_UNLINKED = 5806;
    private static final int ZOE = 5807;

    @Autowired
    private ApplicationContext context;

    @Autowired
    private DatabaseClient database;

    private WebTestClient webTestClient;

    @BeforeEach
    void setUp() {
        webTestClient = WebTestClient.bindToApplicationContext(context)
                .apply(springSecurity())
                .configureClient()
                .responseTimeout(Duration.ofSeconds(15))
                .build();
        for (int quote : QUOTES) {
            ProjectTestFixtures.seedQuote(database, quote, "request-" + quote, "Client " + quote).block();
            run("INSERT INTO projects (id, quote_id, quote_request_id, status) VALUES (" + quote + ", " + quote
                    + ", " + quote + ", 'SCHEDULED')");
        }
        booked(BOOKED, "2027-03-10 14:00:00", "2027-03-10 16:00:00");
        booked(OTHER_JOB, "2027-03-10 15:00:00", "2027-03-10 17:00:00");

        subcontractor(ALICE, "Alice Martin", true, true);
        subcontractor(BRUNO_PARTIAL, "Bruno Partiel", true, true);
        subcontractor(CHLOE_EVALUATION, "Chloé Évaluation", true, true);
        subcontractor(DAN_INSTALLATION, "Dan Installation", true, true);
        subcontractor(EVE_INACTIVE, "Eve Inactive", false, true);
        subcontractor(FRED_UNLINKED, "Fred Sans Compte", true, false);
        subcontractor(ZOE, "zoé Tremblay", true, true);

        for (int id : List.of(ALICE, CHLOE_EVALUATION, DAN_INSTALLATION, EVE_INACTIVE, FRED_UNLINKED, ZOE)) {
            available(id, "2027-03-10 13:00:00", "2027-03-10 17:00:00");
        }
        available(BRUNO_PARTIAL, "2027-03-10 15:00:00", "2027-03-10 17:00:00");

        run("UPDATE site_evaluations SET subcontractor_id = " + CHLOE_EVALUATION
                + ", starts_at = '2027-03-10 15:30:00', ends_at = '2027-03-10 16:30:00' WHERE id = " + EVALUATION);
        installation(DAN_INSTALLATION, OTHER_JOB, "PLANNED");
        installation(ALICE, OTHER_JOB, "CANCELLED");
    }

    @AfterEach
    void tearDown() {
        run("DELETE FROM installations WHERE project_id IN (581, 582, 583, 584)");
        run("DELETE FROM subcontractor_availabilities WHERE subcontractor_id BETWEEN 5801 AND 5807");
        run("DELETE FROM appointments WHERE project_id IN (581, 582, 583, 584)");
        for (int quote : QUOTES) {
            run("UPDATE site_evaluations SET subcontractor_id = " + quote + " WHERE id = " + quote);
            ProjectTestFixtures.removeQuote(database, quote).block();
        }
        run("DELETE FROM subcontractors WHERE id BETWEEN 5801 AND 5807");
    }

    private void run(String sql) {
        database.sql(sql).then().block();
    }

    private void booked(int projectId, String startsAt, String endsAt) {
        run("INSERT INTO appointments (project_id, appointment_type, status, starts_at, ends_at) VALUES ("
                + projectId + ", 'INSTALLATION', 'SCHEDULED', '" + startsAt + "', '" + endsAt + "')");
    }

    private void subcontractor(int id, String name, boolean active, boolean linked) {
        run("INSERT INTO subcontractors (id, full_name, email, phone, active, clerk_user_id, invitation_status) VALUES ("
                + id + ", '" + name + "', 'available-" + id + "@example.org', '5145550100', " + active + ", "
                + (linked ? "'user_available_" + id + "'" : "NULL") + ", 'FAILED')");
    }

    private void available(int subcontractorId, String startsAt, String endsAt) {
        run("INSERT INTO subcontractor_availabilities (subcontractor_id, starts_at, ends_at) VALUES ("
                + subcontractorId + ", '" + startsAt + "', '" + endsAt + "')");
    }

    private void installation(int subcontractorId, int projectId, String status) {
        run("INSERT INTO installations (project_id, subcontractor_id, status, assigned_at) VALUES ("
                + projectId + ", " + subcontractorId + ", '" + status + "', NOW())");
    }

    private WebTestClient signedInAs(Role role) {
        return webTestClient.mutateWith(mockJwt()
                .jwt(jwt -> jwt.subject("user_owner"))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role.name())));
    }

    private String uri(int projectId) {
        return "/api/projects/" + projectId + "/available-subcontractors";
    }

    @Test
    void theOwnerSeesOnlyLinkedActiveSubcontractorsWhoseAvailabilityCoversTheBookedTimeAndWhoAreFree() {
        signedInAs(Role.OWNER).get().uri(uri(BOOKED)).exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.length()").isEqualTo(2)
                .jsonPath("$[0].id").isEqualTo(ALICE)
                .jsonPath("$[0].fullName").isEqualTo("Alice Martin")
                .jsonPath("$[1].id").isEqualTo(ZOE);
    }

    @Test
    void nobodyIsAvailable_returnsAnEmptyList() {
        run("DELETE FROM subcontractor_availabilities WHERE subcontractor_id IN (" + ALICE + ", " + ZOE + ")");

        signedInAs(Role.OWNER).get().uri(uri(BOOKED)).exchange()
                .expectStatus().isOk()
                .expectBody().json("[]");
    }

    @Test
    void aProjectWithoutABookedTimeOrNotScheduled_returns409WithTheMessage_andAnUnknownProject404() {
        signedInAs(Role.OWNER).get().uri(uri(NOT_BOOKED)).header("Accept-Language", "en").exchange()
                .expectStatus().isEqualTo(409)
                .expectBody()
                .jsonPath("$.message")
                .isEqualTo("This project has no booked installation time, so it cannot be assigned.");
        signedInAs(Role.OWNER).get().uri(uri(NOT_BOOKED)).header("Accept-Language", "fr").exchange()
                .expectStatus().isEqualTo(409)
                .expectBody()
                .jsonPath("$.message")
                .isEqualTo("Ce projet n’a pas d’heure d’installation réservée, il ne peut donc pas être assigné.");

        run("UPDATE projects SET status = 'CREATED' WHERE id = " + OTHER_JOB);
        signedInAs(Role.OWNER).get().uri(uri(OTHER_JOB)).exchange().expectStatus().isEqualTo(409);

        signedInAs(Role.OWNER).get().uri(uri(999999)).exchange().expectStatus().isNotFound();
    }

    @Test
    void onlyTheOwnerCanSeeTheAvailableSubcontractors() {
        webTestClient.get().uri(uri(BOOKED)).exchange().expectStatus().isUnauthorized();
        signedInAs(Role.SUBCONTRACTOR).get().uri(uri(BOOKED)).exchange().expectStatus().isForbidden();
        signedInAs(Role.CLIENT).get().uri(uri(BOOKED)).exchange().expectStatus().isForbidden();
    }
}
