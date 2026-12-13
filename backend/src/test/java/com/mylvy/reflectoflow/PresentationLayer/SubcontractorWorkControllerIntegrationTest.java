package com.mylvy.reflectoflow.PresentationLayer;

import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.mockJwt;
import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.springSecurity;

import com.mylvy.reflectoflow.DataLayer.Subcontractor.InvitationStatus;
import com.mylvy.reflectoflow.DataLayer.Subcontractor.Subcontractor;
import com.mylvy.reflectoflow.DataLayer.Subcontractor.SubcontractorRepository;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequest;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequestRepository;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequestStatus;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.SiteEvaluation;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.SiteEvaluationRepository;
import com.mylvy.reflectoflow.DataLayer.subcontractorNotification.SubcontractorNotification;
import com.mylvy.reflectoflow.DataLayer.subcontractorNotification.SubcontractorNotificationRepository;
import com.mylvy.reflectoflow.Security.Role;
import com.mylvy.reflectoflow.TestData;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.reactive.server.WebTestClient;

@SpringBootTest(properties = "spring.r2dbc.url=r2dbc:h2:mem:///site_evaluation_test;DB_CLOSE_DELAY=-1;"
        + "DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE")
@ActiveProfiles("test")
class SubcontractorWorkControllerIntegrationTest {

    private static final String WORK_URI = "/api/subcontractors/me/work";
    private static final String NOTIFICATIONS_URI = "/api/subcontractors/me/notifications";
    private static final String EVALUATION_URI = "/api/site-evaluations/";
    private static final String CAMILLE = "user_camille";
    private static final String JULES = "user_jules";

    @Autowired
    private ApplicationContext context;

    @Autowired
    private QuoteRequestRepository quoteRequests;

    @Autowired
    private SubcontractorRepository subcontractors;

    @Autowired
    private SiteEvaluationRepository siteEvaluations;

    @Autowired
    private SubcontractorNotificationRepository notifications;

    private WebTestClient webTestClient;
    private int camilleId;
    private int julesId;
    private Instant tomorrowNine;

    @BeforeEach
    void setUp() {
        webTestClient = WebTestClient.bindToApplicationContext(context)
                .apply(springSecurity())
                .configureClient()
                .build();
        notifications.deleteAll().block();
        siteEvaluations.deleteAll().block();
        quoteRequests.deleteAll().block();
        subcontractors.deleteAll().block();
        camilleId = saveSubcontractor("Camille Martin", "camille@example.com", CAMILLE);
        julesId = saveSubcontractor("Jules Tremblay", "jules@example.com", JULES);
        tomorrowNine = Instant.now().plus(1, ChronoUnit.DAYS).truncatedTo(ChronoUnit.HOURS);
    }

    private int saveSubcontractor(String name, String email, String clerkUserId) {
        return subcontractors.save(new Subcontractor(
                null, name, email, "5145550100", true, clerkUserId, InvitationStatus.SENT, "inv_" + email)).block().id();
    }

    private int scheduleEvaluation(String requestId, String clientName, int subcontractorId, Instant startsAt) {
        QuoteRequest request = TestData.entity(requestId);
        request.setName(clientName);
        request.setStatus(QuoteRequestStatus.EVALUATION_SCHEDULED);
        int quoteRequestDbId = quoteRequests.save(request).block().getId();
        return siteEvaluations.save(SiteEvaluation.newAssignment(quoteRequestDbId, subcontractorId,
                startsAt, startsAt.plus(2, ChronoUnit.HOURS), Instant.now())).block().id();
    }

    private WebTestClient signedInAs(Role role, String subject) {
        return webTestClient.mutateWith(mockJwt()
                .jwt(jwt -> jwt.subject(subject))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role.name())));
    }

    @Test
    void subcontractor_seesTheirEvaluationsFromToday_sortedByDate_withTheClientContact() {
        scheduleEvaluation("request-later", "Paul Gagnon", camilleId, tomorrowNine.plus(1, ChronoUnit.DAYS));
        int soonest = scheduleEvaluation("request-soon", "Marie Tremblay", camilleId, tomorrowNine);
        scheduleEvaluation("request-past", "Ancien Client", camilleId, tomorrowNine.minus(3, ChronoUnit.DAYS));
        scheduleEvaluation("request-jules", "Client de Jules", julesId, tomorrowNine);

        signedInAs(Role.SUBCONTRACTOR, CAMILLE).get().uri(WORK_URI).exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.length()").isEqualTo(2)
                .jsonPath("$[0].id").isEqualTo(soonest)
                .jsonPath("$[0].type").isEqualTo("SITE_EVALUATION")
                .jsonPath("$[0].clientName").isEqualTo("Marie Tremblay")
                .jsonPath("$[0].clientPhone").isEqualTo("5145551234")
                .jsonPath("$[0].street").isEqualTo("123 Rue Principale")
                .jsonPath("$[0].startsAt").exists()
                .jsonPath("$[1].clientName").isEqualTo("Paul Gagnon")
                .jsonPath("$[0].email").doesNotExist();
    }

    @Test
    void withoutAToken_returns401_andOtherRoles_return403() {
        webTestClient.get().uri(WORK_URI).exchange().expectStatus().isUnauthorized();
        signedInAs(Role.OWNER, "user_owner").get().uri(WORK_URI).exchange().expectStatus().isForbidden();
        signedInAs(Role.CLIENT, "user_client").get().uri(NOTIFICATIONS_URI).exchange().expectStatus().isForbidden();
    }

    @Test
    void subcontractor_seesTheirUnreadNotifications_newestFirst_withTheAddress() {
        int evaluation = scheduleEvaluation("request-1", "Marie Tremblay", camilleId, tomorrowNine);
        Instant now = Instant.now();
        notifications.save(SubcontractorNotification.reassigned(camilleId, evaluation, tomorrowNine, now.minusSeconds(60))).block();
        notifications.save(SubcontractorNotification.rescheduled(
                camilleId, evaluation, tomorrowNine, tomorrowNine.plus(1, ChronoUnit.DAYS), now)).block();
        notifications.save(SubcontractorNotification.reassigned(julesId, evaluation, tomorrowNine, now)).block();

        signedInAs(Role.SUBCONTRACTOR, CAMILLE).get().uri(NOTIFICATIONS_URI).exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.length()").isEqualTo(2)
                .jsonPath("$[0].kind").isEqualTo("RESCHEDULED")
                .jsonPath("$[0].newStartsAt").exists()
                .jsonPath("$[0].street").isEqualTo("123 Rue Principale")
                .jsonPath("$[1].kind").isEqualTo("REASSIGNED");
    }

    @Test
    void subcontractor_dismissesTheirNotification_andCannotDismissAnotherOne() {
        int evaluation = scheduleEvaluation("request-1", "Marie Tremblay", camilleId, tomorrowNine);
        int camilleNotification = notifications.save(
                SubcontractorNotification.reassigned(camilleId, evaluation, tomorrowNine, Instant.now())).block().id();
        int julesNotification = notifications.save(
                SubcontractorNotification.reassigned(julesId, evaluation, tomorrowNine, Instant.now())).block().id();

        signedInAs(Role.SUBCONTRACTOR, CAMILLE).post().uri(NOTIFICATIONS_URI + "/" + camilleNotification + "/read")
                .exchange().expectStatus().isNoContent();
        signedInAs(Role.SUBCONTRACTOR, CAMILLE).post().uri(NOTIFICATIONS_URI + "/" + camilleNotification + "/read")
                .exchange().expectStatus().isNotFound();
        signedInAs(Role.SUBCONTRACTOR, CAMILLE).post().uri(NOTIFICATIONS_URI + "/" + julesNotification + "/read")
                .exchange().expectStatus().isNotFound();

        signedInAs(Role.SUBCONTRACTOR, CAMILLE).get().uri(NOTIFICATIONS_URI).exchange()
                .expectBody().jsonPath("$.length()").isEqualTo(0);
        signedInAs(Role.SUBCONTRACTOR, JULES).get().uri(NOTIFICATIONS_URI).exchange()
                .expectBody().jsonPath("$.length()").isEqualTo(1);
    }

    @Test
    void theAssignee_opensTheirEvaluation_andTheFormerAssigneeIsDenied() {
        int evaluation = scheduleEvaluation("request-1", "Marie Tremblay", camilleId, tomorrowNine);

        signedInAs(Role.SUBCONTRACTOR, CAMILLE).get().uri(EVALUATION_URI + evaluation).exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.id").isEqualTo(evaluation)
                .jsonPath("$.clientName").isEqualTo("Marie Tremblay")
                .jsonPath("$.quoteRequestId").isEqualTo("request-1")
                .jsonPath("$.status").isEqualTo("IN_PROGRESS");

        SiteEvaluation saved = siteEvaluations.findById(evaluation).block();
        siteEvaluations.save(saved.withAssignment(julesId, saved.startsAt(), saved.endsAt())).block();

        signedInAs(Role.SUBCONTRACTOR, CAMILLE).get().uri(EVALUATION_URI + evaluation).exchange()
                .expectStatus().isNotFound();
        signedInAs(Role.SUBCONTRACTOR, JULES).get().uri(EVALUATION_URI + evaluation).exchange()
                .expectStatus().isOk();
        signedInAs(Role.OWNER, "user_owner").get().uri(EVALUATION_URI + evaluation).exchange()
                .expectStatus().isForbidden();
    }
}
