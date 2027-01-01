package com.mylvy.reflectoflow.PresentationLayer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.mockJwt;
import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.springSecurity;

import com.mylvy.reflectoflow.DataLayer.Subcontractor.InvitationStatus;
import com.mylvy.reflectoflow.DataLayer.Subcontractor.Subcontractor;
import com.mylvy.reflectoflow.DataLayer.Subcontractor.SubcontractorRepository;
import com.mylvy.reflectoflow.DataLayer.subcontractorAvailability.SubcontractorAvailability;
import com.mylvy.reflectoflow.DataLayer.subcontractorAvailability.SubcontractorAvailabilityRepository;
import com.mylvy.reflectoflow.Security.Role;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.reactive.server.WebTestClient;

@SpringBootTest(properties = {
        "spring.r2dbc.url=r2dbc:h2:mem:///subcontractor_availability_test;DB_CLOSE_DELAY=-1;"
                + "DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE;MODE=PostgreSQL",
        "spring.r2dbc.pool.initial-size=0",
        "spring.r2dbc.pool.max-size=1",
        "spring.r2dbc.pool.max-acquire-time=15s"
})
@ActiveProfiles("test")
class SubcontractorAvailabilityIntegrationTest {

    private static final String MY_AVAILABILITIES = "/api/subcontractors/me/availabilities";
    private static final String CAMILLE = "user_camille";
    private static final String JULES = "user_jules";

    @Autowired
    private ApplicationContext context;

    @Value("${app.time-zone}")
    private ZoneId businessZone;

    @Autowired
    private SubcontractorRepository subcontractors;

    @Autowired
    private SubcontractorAvailabilityRepository availabilities;

    private WebTestClient webTestClient;
    private int camilleId;
    private int julesId;
    private LocalDate tomorrow;

    @BeforeEach
    void setUp() {
        webTestClient = WebTestClient.bindToApplicationContext(context)
                .apply(springSecurity())
                .configureClient()
                .build();
        availabilities.deleteAll().block();
        subcontractors.deleteAll().block();
        camilleId = saveSubcontractor("Camille Martin", "camille@example.com", CAMILLE);
        julesId = saveSubcontractor("Jules Tremblay", "jules@example.com", JULES);
        tomorrow = LocalDate.now(businessZone).plusDays(1);
    }

    private int saveSubcontractor(String name, String email, String clerkUserId) {
        return subcontractors.save(new Subcontractor(
                null, name, email, "5145550100", true, clerkUserId, InvitationStatus.SENT, "inv_" + email)).block().id();
    }

    private WebTestClient signedInAs(Role role, String subject) {
        return webTestClient.mutateWith(mockJwt()
                .jwt(jwt -> jwt.subject(subject))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role.name())));
    }

    private WebTestClient.ResponseSpec add(String subject, LocalDate date, String startTime, String endTime) {
        return signedInAs(Role.SUBCONTRACTOR, subject).post().uri(MY_AVAILABILITIES)
                .header("Accept-Language", "en")
                .bodyValue(Map.of("date", date.toString(), "startTime", startTime, "endTime", endTime))
                .exchange();
    }

    private String atBusinessTime(LocalDate date, String time) {
        return date.atTime(LocalTime.parse(time)).atZone(businessZone).toInstant().toString();
    }

    @Test
    void subcontractor_addsAnAvailability_andSeesItSortedWithTheOthers_andTheOwnerSeesIt() {
        add(CAMILLE, tomorrow.plusDays(1), "08:00", "12:00").expectStatus().isCreated();
        add(CAMILLE, tomorrow, "13:00", "17:30").expectStatus().isCreated()
                .expectBody()
                .jsonPath("$.id").isNumber()
                .jsonPath("$.startsAt").isEqualTo(atBusinessTime(tomorrow, "13:00"))
                .jsonPath("$.endsAt").isEqualTo(atBusinessTime(tomorrow, "17:30"));
        add(JULES, tomorrow, "09:00", "10:00").expectStatus().isCreated();

        signedInAs(Role.SUBCONTRACTOR, CAMILLE).get().uri(MY_AVAILABILITIES).exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.timeZone").isEqualTo(businessZone.getId())
                .jsonPath("$.availabilities.length()").isEqualTo(2)
                .jsonPath("$.availabilities[0].startsAt").isEqualTo(atBusinessTime(tomorrow, "13:00"))
                .jsonPath("$.availabilities[1].startsAt").isEqualTo(atBusinessTime(tomorrow.plusDays(1), "08:00"));

        signedInAs(Role.OWNER, "user_owner").get().uri("/api/subcontractors/" + camilleId + "/availabilities")
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.timeZone").isEqualTo(businessZone.getId())
                .jsonPath("$.availabilities.length()").isEqualTo(2)
                .jsonPath("$.availabilities[0].startsAt").isEqualTo(atBusinessTime(tomorrow, "13:00"))
                .jsonPath("$.availabilities[0].endsAt").isEqualTo(atBusinessTime(tomorrow, "17:30"));
    }

    @Test
    void anEndBeforeTheStart_orAPastDate_returns400WithTheFieldMessage_andNothingIsSaved() {
        add(CAMILLE, tomorrow, "12:00", "09:00").expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.errors[0].field").isEqualTo("endTime")
                .jsonPath("$.errors[0].message").isEqualTo("Choose an end time after the start time.");
        add(CAMILLE, tomorrow.minusDays(2), "09:00", "12:00").expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.errors[0].field").isEqualTo("date")
                .jsonPath("$.errors[0].message").isEqualTo("Choose today or a later date.");

        assertThat(availabilities.count().block()).isZero();
    }

    @Test
    void subcontractor_removesTheirAvailability_butNotSomeoneElses() {
        int camilleSlot = saveAvailability(camilleId);
        int julesSlot = saveAvailability(julesId);

        signedInAs(Role.SUBCONTRACTOR, CAMILLE).delete().uri(MY_AVAILABILITIES + "/" + julesSlot).exchange()
                .expectStatus().isNotFound();
        signedInAs(Role.SUBCONTRACTOR, CAMILLE).delete().uri(MY_AVAILABILITIES + "/" + camilleSlot).exchange()
                .expectStatus().isNoContent();

        assertThat(availabilities.findAll().map(SubcontractorAvailability::id).collectList().block())
                .containsExactly(julesSlot);
    }

    @Test
    void availabilitiesRequireTheirRole() {
        webTestClient.get().uri(MY_AVAILABILITIES).exchange().expectStatus().isUnauthorized();
        signedInAs(Role.OWNER, "user_owner").get().uri(MY_AVAILABILITIES).exchange().expectStatus().isForbidden();
        signedInAs(Role.SUBCONTRACTOR, CAMILLE).get().uri("/api/subcontractors/" + julesId + "/availabilities")
                .exchange().expectStatus().isForbidden();
        signedInAs(Role.SUBCONTRACTOR, "unlinked_user").get().uri(MY_AVAILABILITIES).exchange()
                .expectStatus().isForbidden();
    }

    private int saveAvailability(int subcontractorId) {
        Instant startsAt = Instant.parse(atBusinessTime(tomorrow, "09:00"));
        return availabilities.save(new SubcontractorAvailability(
                null, subcontractorId, startsAt, startsAt.plus(Duration.ofHours(1)))).block().id();
    }
}
