package com.mylvy.reflectoflow.PresentationLayer;

import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.mockJwt;
import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.springSecurity;

import com.mylvy.reflectoflow.DataLayer.Subcontractor.InvitationStatus;
import com.mylvy.reflectoflow.DataLayer.Subcontractor.Subcontractor;
import com.mylvy.reflectoflow.DataLayer.Subcontractor.SubcontractorRepository;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequest;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequestRepository;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequestStatus;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.QuoteFilmType;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.SiteEvaluation;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.SiteEvaluationRepository;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.SiteEvaluationStatus;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.WindowMeasurement;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.WindowMeasurementRepository;
import com.mylvy.reflectoflow.DataLayer.subcontractorNotification.SubcontractorNotification;
import com.mylvy.reflectoflow.DataLayer.subcontractorNotification.SubcontractorNotificationRepository;
import com.mylvy.reflectoflow.Security.Role;
import com.mylvy.reflectoflow.TestData;
import java.math.BigDecimal;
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

@SpringBootTest(properties = "spring.r2dbc.url=r2dbc:h2:mem:///subcontractor_work_test;DB_CLOSE_DELAY=-1;"
        + "DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE;MODE=PostgreSQL")
@ActiveProfiles("test")
class SubcontractorWorkControllerIntegrationTest {

    private static final String WORK_URI = "/api/subcontractors/me/work";
    private static final String COMPLETED_WORK_URI = WORK_URI + "?status=COMPLETED";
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
    private WindowMeasurementRepository windows;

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
        return siteEvaluations.save(TestData.assignedEvaluation(quoteRequestDbId, subcontractorId,
                startsAt, startsAt.plus(2, ChronoUnit.HOURS), Instant.now())).block().id();
    }

    private int saveCompletedEvaluation() {
        Instant startsAt = Instant.parse("2026-12-01T15:00:00Z");
        Instant assignedAt = startsAt.minus(4, ChronoUnit.DAYS);
        QuoteRequest request = TestData.entity("completed-request", QuoteRequestStatus.EVALUATION_SCHEDULED,
                assignedAt.minus(1, ChronoUnit.DAYS));
        int quoteRequestDbId = quoteRequests.save(request).block().getId();
        return siteEvaluations.save(new SiteEvaluation(null, quoteRequestDbId, camilleId, startsAt,
                startsAt.plus(2, ChronoUnit.HOURS), assignedAt, SiteEvaluationStatus.COMPLETED,
                Instant.parse("2026-12-01T16:24:00Z"), "Moderate", new BigDecimal("3.25"),
                "Keep west entrance clear.")).block().id();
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
                .jsonPath("$[0].completedAt").doesNotHaveJsonPath()
                .jsonPath("$[0].completedRecord").doesNotHaveJsonPath()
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
    void theAssignee_canReopenAllSavedFindingsWithTheOriginalCompletionTime() {
        int evaluation = saveCompletedEvaluation();
        windows.save(new WindowMeasurement(null, evaluation, "Front lobby", new BigDecimal("152.50"),
                new BigDecimal("219.75"), 2, "Tempered glass", QuoteFilmType.PRIVACY,
                new BigDecimal("8.75"), "m²")).block();
        windows.save(new WindowMeasurement(null, evaluation, null, new BigDecimal("75.00"),
                new BigDecimal("100.50"), 1, null, QuoteFilmType.SOLAR, null, null)).block();

        String expected = """
                {
                  "id": %d,
                  "type": "SITE_EVALUATION",
                  "quoteRequestId": "completed-request",
                  "clientName": "Marie Tremblay",
                  "clientPhone": "5145551234",
                  "street": "123 Rue Principale",
                  "city": "Chambly",
                  "province": "QC",
                  "postalCode": "J3L 1A1",
                  "startsAt": "2026-12-01T15:00:00Z",
                  "endsAt": "2026-12-01T17:00:00Z",
                  "status": "COMPLETED",
                  "completedAt": "2026-12-01T16:24:00Z",
                  "completedRecord": {
                    "quoteOutcome": { "status": "UNKNOWN" },
                    "installationDifficulty": "Moderate",
                    "expectedWorkHours": 3.25,
                    "siteNotes": "Keep west entrance clear.",
                    "windowMeasurements": [
                      {
                        "location": "Front lobby", "width": 152.50, "height": 219.75, "lengthUnit": "cm",
                        "quantity": 2, "surfaceType": "Tempered glass", "recommendedFilm": "PRIVACY",
                        "materialAmount": 8.75, "materialUnit": "m²"
                      },
                      {
                        "width": 75.00, "height": 100.50, "lengthUnit": "cm",
                        "quantity": 1, "recommendedFilm": "SOLAR"
                      }
                    ]
                  }
                }
                """.formatted(evaluation);

        WebTestClient client = signedInAs(Role.SUBCONTRACTOR, CAMILLE);
        for (int read = 0; read < 2; read++) {
            client.get().uri(EVALUATION_URI + evaluation).exchange()
                    .expectStatus().isOk()
                    .expectBody()
                    .json(expected)
                    .jsonPath("$.completedRecord.quoteOutcome.draftQuote").doesNotHaveJsonPath()
                    .jsonPath("$.completedRecord.windowMeasurements[1].location").doesNotExist()
                    .jsonPath("$.completedRecord.windowMeasurements[1].surfaceType").doesNotExist()
                    .jsonPath("$.completedRecord.windowMeasurements[1].materialAmount").doesNotExist()
                    .jsonPath("$.completedRecord.windowMeasurements[1].materialUnit").doesNotExist();
        }
    }

    @Test
    void savedFindings_areRestrictedToTheActiveLinkedSubcontractorAssignedToTheEvaluation() {
        String uri = EVALUATION_URI + saveCompletedEvaluation();

        signedInAs(Role.SUBCONTRACTOR, JULES).get().uri(uri).exchange()
                .expectStatus().isNotFound()
                .expectBody().jsonPath("$.completedRecord").doesNotHaveJsonPath();
        signedInAs(Role.OWNER, CAMILLE).get().uri(uri).exchange().expectStatus().isForbidden();
        signedInAs(Role.SUBCONTRACTOR, "unlinked_user").get().uri(uri).exchange().expectStatus().isForbidden();

        Subcontractor assignee = subcontractors.findById(camilleId).block();
        subcontractors.save(new Subcontractor(assignee.id(), assignee.fullName(), assignee.email(), assignee.phone(),
                false, assignee.clerkUserId(), assignee.invitationStatus(), assignee.clerkInvitationId())).block();

        signedInAs(Role.SUBCONTRACTOR, CAMILLE).get().uri(uri).exchange().expectStatus().isForbidden();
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
                .jsonPath("$.status").isEqualTo("IN_PROGRESS")
                .jsonPath("$.startsAt").isEqualTo(tomorrowNine.toString())
                .jsonPath("$.endsAt").isEqualTo(tomorrowNine.plus(2, ChronoUnit.HOURS).toString())
                .jsonPath("$.completedAt").doesNotHaveJsonPath()
                .jsonPath("$.completedRecord").doesNotHaveJsonPath();

        SiteEvaluation saved = siteEvaluations.findById(evaluation).block();
        siteEvaluations.save(saved.withAssignment(julesId, saved.startsAt(), saved.endsAt())).block();

        signedInAs(Role.SUBCONTRACTOR, CAMILLE).get().uri(EVALUATION_URI + evaluation).exchange()
                .expectStatus().isNotFound();
        signedInAs(Role.SUBCONTRACTOR, JULES).get().uri(EVALUATION_URI + evaluation).exchange()
                .expectStatus().isOk();
        signedInAs(Role.OWNER, "user_owner").get().uri(EVALUATION_URI + evaluation).exchange()
                .expectStatus().isForbidden();
    }

    @Test
    void completedWork_returnsOnlyTheAssigneesCompletedHistory_newestCompletionFirst() {
        Instant appointment = Instant.parse("2026-12-01T14:00:00Z");
        Instant newestCompletion = Instant.parse("2026-12-04T17:30:00Z");
        int newest = scheduleEvaluation("request-newest-completion", "Marie Tremblay", camilleId,
                appointment.plus(2, ChronoUnit.DAYS));
        markCompleted(newest, newestCompletion);
        int older = scheduleEvaluation("request-older-completion", "Paul Gagnon", camilleId,
                appointment.plus(1, ChronoUnit.DAYS));
        markCompleted(older, Instant.parse("2026-12-02T17:00:00Z"));
        int tied = scheduleEvaluation("request-tied-completion", "Louise Roy", camilleId, appointment);
        markCompleted(tied, newestCompletion);
        int legacy = scheduleEvaluation("request-legacy-completion", "Sophie Côté", camilleId, appointment);
        markCompleted(legacy, null);
        int jules = scheduleEvaluation("request-other-completion", "Client de Jules", julesId, appointment);
        markCompleted(jules, newestCompletion);
        scheduleEvaluation("request-upcoming", "Simon Bouchard", camilleId, tomorrowNine);

        signedInAs(Role.SUBCONTRACTOR, CAMILLE).get().uri(COMPLETED_WORK_URI).exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.length()").isEqualTo(4)
                .jsonPath("$[0].id").isEqualTo(newest)
                .jsonPath("$[0].type").isEqualTo("SITE_EVALUATION")
                .jsonPath("$[0].quoteRequestId").isEqualTo("request-newest-completion")
                .jsonPath("$[0].clientName").isEqualTo("Marie Tremblay")
                .jsonPath("$[0].clientPhone").isEqualTo("5145551234")
                .jsonPath("$[0].street").isEqualTo("123 Rue Principale")
                .jsonPath("$[0].startsAt").isEqualTo("2026-12-03T14:00:00Z")
                .jsonPath("$[0].endsAt").isEqualTo("2026-12-03T16:00:00Z")
                .jsonPath("$[0].status").isEqualTo("COMPLETED")
                .jsonPath("$[0].completedAt").isEqualTo("2026-12-04T17:30:00Z")
                .jsonPath("$[0].completedRecord").doesNotExist()
                .jsonPath("$[1].id").isEqualTo(tied)
                .jsonPath("$[2].id").isEqualTo(older)
                .jsonPath("$[3].id").isEqualTo(legacy)
                .jsonPath("$[3].completedAt").doesNotExist();
    }

    @Test
    void completedWork_isEmptyWithoutCompletedAssignments_andRequiresTheSubcontractorRole() {
        scheduleEvaluation("request-upcoming", "Simon Bouchard", camilleId, tomorrowNine);

        signedInAs(Role.SUBCONTRACTOR, CAMILLE).get().uri(COMPLETED_WORK_URI).exchange()
                .expectStatus().isOk()
                .expectBody().jsonPath("$.length()").isEqualTo(0);
        signedInAs(Role.OWNER, CAMILLE).get().uri(COMPLETED_WORK_URI).exchange().expectStatus().isForbidden();
    }

    @Test
    void unsupportedWorkStatus_returnsBadRequest() {
        signedInAs(Role.SUBCONTRACTOR, CAMILLE).get().uri(WORK_URI + "?status=UNSUPPORTED").exchange()
                .expectStatus().isBadRequest();
    }

    private void markCompleted(int evaluationId, Instant completedAt) {
        SiteEvaluation evaluation = siteEvaluations.findById(evaluationId).block();
        siteEvaluations.save(new SiteEvaluation(evaluation.id(), evaluation.quoteRequestId(),
                evaluation.subcontractorId(), evaluation.startsAt(), evaluation.endsAt(), evaluation.assignedAt(),
                SiteEvaluationStatus.COMPLETED, completedAt, "STANDARD", new BigDecimal("2.5"), "Side entrance"))
                .block();
    }
}
