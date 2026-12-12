package com.mylvy.reflectoflow.PresentationLayer;

import static org.assertj.core.api.Assertions.assertThat;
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
import com.mylvy.reflectoflow.DataLayer.subcontractorNotification.NotificationKind;
import com.mylvy.reflectoflow.DataLayer.subcontractorNotification.SubcontractorNotification;
import com.mylvy.reflectoflow.DataLayer.subcontractorNotification.SubcontractorNotificationRepository;
import com.mylvy.reflectoflow.Security.Role;
import com.mylvy.reflectoflow.TestData;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.reactive.server.WebTestClient;

@SpringBootTest(properties = "spring.r2dbc.url=r2dbc:h2:mem:///site_evaluation_test;DB_CLOSE_DELAY=-1;"
        + "DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE")
@ActiveProfiles("test")
class OwnerSiteEvaluationChangeIntegrationTest {

    private static final String LIST_URI = "/api/owner/site-evaluations";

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
    private int evaluationId;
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
        camilleId = saveSubcontractor("Camille Martin", "camille@example.com", true);
        julesId = saveSubcontractor("Jules Tremblay", "jules@example.com", true);
        saveSubcontractor("Ancien Employé", "ancien@example.com", false);
        tomorrowNine = Instant.now().plus(1, ChronoUnit.DAYS).truncatedTo(ChronoUnit.HOURS);
        evaluationId = scheduleEvaluation("request-1", "Marie Tremblay", camilleId, tomorrowNine, QuoteRequestStatus.EVALUATION_SCHEDULED);
    }

    private int saveSubcontractor(String name, String email, boolean active) {
        return subcontractors.save(new Subcontractor(
                null, name, email, "5145550100", active, null, InvitationStatus.SENT, "inv_" + email)).block().id();
    }

    private int scheduleEvaluation(String requestId, String clientName, int subcontractorId, Instant startsAt,
                                   QuoteRequestStatus status) {
        QuoteRequest request = TestData.entity(requestId);
        request.setName(clientName);
        request.setStatus(status);
        int quoteRequestDbId = quoteRequests.save(request).block().getId();
        return siteEvaluations.save(SiteEvaluation.newAssignment(quoteRequestDbId, subcontractorId,
                startsAt, startsAt.plus(2, ChronoUnit.HOURS), Instant.now())).block().id();
    }

    private WebTestClient signedInAs(Role role) {
        return webTestClient.mutateWith(mockJwt().authorities(new SimpleGrantedAuthority("ROLE_" + role.name())));
    }

    private WebTestClient.ResponseSpec change(WebTestClient client, int id, int subcontractorId, Instant startsAt) {
        return client.put().uri(LIST_URI + "/" + id)
                .contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.ACCEPT_LANGUAGE, "fr")
                .bodyValue("{\"subcontractorId\":" + subcontractorId + ",\"startsAt\":\"" + startsAt + "\"}")
                .exchange();
    }

    private List<SubcontractorNotification> notificationsOf(int subcontractorId) {
        return notifications.findAll().filter(n -> n.subcontractorId() == subcontractorId).collectList().block();
    }

    @Test
    void owner_seesTheScheduledEvaluationsFromToday_sortedByDate() {
        scheduleEvaluation("request-2", "Paul Gagnon", julesId, tomorrowNine.minus(12, ChronoUnit.HOURS),
                QuoteRequestStatus.EVALUATION_SCHEDULED);
        scheduleEvaluation("request-old", "Ancien Client", julesId, tomorrowNine.minus(3, ChronoUnit.DAYS),
                QuoteRequestStatus.EVALUATION_SCHEDULED);
        scheduleEvaluation("request-done", "Client Terminé", julesId, tomorrowNine.plus(2, ChronoUnit.DAYS),
                QuoteRequestStatus.QUOTED);

        signedInAs(Role.OWNER).get().uri(LIST_URI).exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.length()").isEqualTo(2)
                .jsonPath("$[0].clientName").isEqualTo("Paul Gagnon")
                .jsonPath("$[0].subcontractorName").isEqualTo("Jules Tremblay")
                .jsonPath("$[1].id").isEqualTo(evaluationId)
                .jsonPath("$[1].quoteRequestId").isEqualTo("request-1");
    }

    @Test
    void owner_opensOneScheduledEvaluation_orGets404() {
        signedInAs(Role.OWNER).get().uri(LIST_URI + "/" + evaluationId).exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.clientName").isEqualTo("Marie Tremblay")
                .jsonPath("$.subcontractorId").isEqualTo(camilleId);

        signedInAs(Role.OWNER).get().uri(LIST_URI + "/999999").exchange().expectStatus().isNotFound();
    }

    @Test
    void owner_movesTheEvaluation_andTheSubcontractorIsNotified() {
        Instant later = tomorrowNine.plus(1, ChronoUnit.DAYS);

        change(signedInAs(Role.OWNER), evaluationId, camilleId, later)
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.subcontractorName").isEqualTo("Camille Martin")
                .jsonPath("$.startsAt").exists();

        SiteEvaluation saved = siteEvaluations.findById(evaluationId).block();
        assertThat(saved.startsAt()).isEqualTo(later);
        assertThat(notificationsOf(camilleId)).singleElement()
                .satisfies(n -> {
                    assertThat(n.kind()).isEqualTo(NotificationKind.RESCHEDULED);
                    assertThat(n.newStartsAt()).isEqualTo(later);
                });
    }

    @Test
    void movingWithinItsOwnTimeSlot_isNotAConflict() {
        change(signedInAs(Role.OWNER), evaluationId, camilleId, tomorrowNine.plus(1, ChronoUnit.HOURS))
                .expectStatus().isOk();
    }

    @Test
    void aSubcontractorBookedAtThatTime_isRefused_andNothingChanges() {
        scheduleEvaluation("request-2", "Paul Gagnon", julesId, tomorrowNine, QuoteRequestStatus.EVALUATION_SCHEDULED);

        change(signedInAs(Role.OWNER), evaluationId, julesId, tomorrowNine.plus(1, ChronoUnit.HOURS))
                .expectStatus().isEqualTo(409)
                .expectBody()
                .jsonPath("$.errors[0].field").isEqualTo("subcontractorId")
                .jsonPath("$.errors[0].code").isEqualTo("siteEvaluation.subcontractor.unavailable");

        assertThat(siteEvaluations.findById(evaluationId).block().subcontractorId()).isEqualTo(camilleId);
        assertThat(notifications.count().block()).isZero();
    }

    @Test
    void anEvaluationThatIsNoLongerScheduled_cannotBeChanged() {
        int done = scheduleEvaluation("request-done", "Client Terminé", camilleId, tomorrowNine.plus(3, ChronoUnit.DAYS),
                QuoteRequestStatus.QUOTED);

        change(signedInAs(Role.OWNER), done, camilleId, tomorrowNine.plus(4, ChronoUnit.DAYS))
                .expectStatus().isEqualTo(409)
                .expectBody()
                .jsonPath("$.errors[0].code").isEqualTo("siteEvaluation.notChangeable")
                .jsonPath("$.errors[0].message").isEqualTo(
                        "Cette évaluation ne peut plus être modifiée. Actualisez la liste des évaluations planifiées.");
    }

    @Test
    void onlyTheOwner_canListOrChangeEvaluations() {
        webTestClient.get().uri(LIST_URI).exchange().expectStatus().isUnauthorized();
        signedInAs(Role.SUBCONTRACTOR).get().uri(LIST_URI).exchange().expectStatus().isForbidden();
        change(signedInAs(Role.CLIENT), evaluationId, julesId, tomorrowNine).expectStatus().isForbidden();
    }
}
