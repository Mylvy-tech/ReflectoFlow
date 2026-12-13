package com.mylvy.reflectoflow.PresentationLayer;

import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.mockJwt;
import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.springSecurity;

import com.mylvy.reflectoflow.DataLayer.Subcontractor.InvitationStatus;
import com.mylvy.reflectoflow.DataLayer.Subcontractor.Subcontractor;
import com.mylvy.reflectoflow.DataLayer.Subcontractor.SubcontractorRepository;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequestRepository;
import com.mylvy.reflectoflow.DataLayer.subcontractorNotification.SubcontractorNotificationRepository;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequestStatus;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.SiteEvaluationRepository;
import com.mylvy.reflectoflow.Security.Role;
import com.mylvy.reflectoflow.TestData;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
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
import reactor.test.StepVerifier;

@SpringBootTest(properties = "spring.r2dbc.url=r2dbc:h2:mem:///site_evaluation_test;DB_CLOSE_DELAY=-1;"
        + "DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE")
@ActiveProfiles("test")
class OwnerSiteEvaluationControllerIntegrationTest {

    private static final String REQUEST_ID = "request-1";
    private static final String ASSIGN_URI = "/api/owner/quote-requests/" + REQUEST_ID + "/site-evaluation";
    private static final String NEW_REQUESTS_URI = "/api/owner/quote-requests/new";
    private static final String SUBCONTRACTORS_URI = "/api/owner/subcontractors";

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
    private int formerId;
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
        quoteRequests.save(TestData.entity(REQUEST_ID)).block();
        camilleId = saveSubcontractor("Camille Martin", "camille@example.com", true);
        julesId = saveSubcontractor("Jules Tremblay", "jules@example.com", true);
        formerId = saveSubcontractor("Ancien Employé", "ancien@example.com", false);
        saveSubcontractor("amélie Côté", "amelie@example.com", true);
        tomorrowNine = Instant.now().plus(1, ChronoUnit.DAYS).truncatedTo(ChronoUnit.HOURS);
    }

    private int saveSubcontractor(String name, String email, boolean active) {
        return subcontractors.save(new Subcontractor(
                null, name, email, "5145550100", active, "user_" + email, InvitationStatus.SENT, "inv_" + email)).block().id();
    }

    private WebTestClient signedInAs(Role role) {
        return webTestClient.mutateWith(mockJwt().authorities(new SimpleGrantedAuthority("ROLE_" + role.name())));
    }

    private WebTestClient.ResponseSpec assign(WebTestClient client, String uri, Object subcontractorId, Object startsAt) {
        return client.post().uri(uri)
                .contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.ACCEPT_LANGUAGE, "fr")
                .bodyValue("{\"subcontractorId\":" + subcontractorId + ",\"startsAt\":"
                        + (startsAt == null ? "null" : "\"" + startsAt + "\"") + "}")
                .exchange();
    }

    @Test
    void owner_assignsANewRequest_andItLeavesTheNewRequests() {
        assign(signedInAs(Role.OWNER), ASSIGN_URI, camilleId, tomorrowNine)
                .expectStatus().isCreated()
                .expectBody()
                .jsonPath("$.quoteRequestId").isEqualTo(REQUEST_ID)
                .jsonPath("$.quoteRequestStatus").isEqualTo("EVALUATION_SCHEDULED")
                .jsonPath("$.subcontractorId").isEqualTo(camilleId)
                .jsonPath("$.subcontractorName").isEqualTo("Camille Martin")
                .jsonPath("$.startsAt").exists()
                .jsonPath("$.endsAt").exists();

        StepVerifier.create(quoteRequests.findQuoteRequestByQuoteRequestId(REQUEST_ID))
                .expectNextMatches(request -> request.getStatus() == QuoteRequestStatus.EVALUATION_SCHEDULED)
                .verifyComplete();
        signedInAs(Role.OWNER).get().uri(NEW_REQUESTS_URI).exchange()
                .expectStatus().isOk()
                .expectBody().json("[]");
    }

    @Test
    void aDateInThePast_isRefused() {
        assign(signedInAs(Role.OWNER), ASSIGN_URI, camilleId, Instant.now().minus(1, ChronoUnit.HOURS))
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.errors[0].field").isEqualTo("startsAt")
                .jsonPath("$.errors[0].message").isEqualTo("Choisissez une date et une heure à venir.");

        StepVerifier.create(siteEvaluations.count()).expectNext(0L).verifyComplete();
    }

    @Test
    void aSubcontractorAlreadyBooked_isRefused_withAWarning() {
        quoteRequests.save(TestData.entity("request-2")).block();
        assign(signedInAs(Role.OWNER), "/api/owner/quote-requests/request-2/site-evaluation", camilleId, tomorrowNine)
                .expectStatus().isCreated();

        assign(signedInAs(Role.OWNER), ASSIGN_URI, camilleId, tomorrowNine.plus(1, ChronoUnit.HOURS))
                .expectStatus().isEqualTo(409)
                .expectBody()
                .jsonPath("$.errors[0].field").isEqualTo("subcontractorId")
                .jsonPath("$.errors[0].code").isEqualTo("siteEvaluation.subcontractor.unavailable");

        StepVerifier.create(quoteRequests.findQuoteRequestByQuoteRequestId(REQUEST_ID))
                .expectNextMatches(request -> request.getStatus() == QuoteRequestStatus.SUBMITTED)
                .verifyComplete();
    }

    @Test
    void anotherSubcontractor_canTakeTheSameTime() {
        quoteRequests.save(TestData.entity("request-2")).block();
        assign(signedInAs(Role.OWNER), "/api/owner/quote-requests/request-2/site-evaluation", camilleId, tomorrowNine)
                .expectStatus().isCreated();

        assign(signedInAs(Role.OWNER), ASSIGN_URI, julesId, tomorrowNine).expectStatus().isCreated();
    }

    @Test
    void aRequestAlreadyAssigned_cannotBeAssignedAgain() {
        assign(signedInAs(Role.OWNER), ASSIGN_URI, camilleId, tomorrowNine).expectStatus().isCreated();

        assign(signedInAs(Role.OWNER), ASSIGN_URI, julesId, tomorrowNine.plus(1, ChronoUnit.DAYS))
                .expectStatus().isEqualTo(409)
                .expectBody()
                .jsonPath("$.errors[0].code").isEqualTo("siteEvaluation.quoteRequest.notNew");
    }

    @Test
    void missingFields_areRefused() {
        assign(signedInAs(Role.OWNER), ASSIGN_URI, null, null)
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.errors.length()").isEqualTo(2);
    }

    @Test
    void anInactiveOrUnknownSubcontractor_isRefused_onTheSubcontractorField() {
        for (int subcontractorId : new int[] {formerId, 999_999}) {
            assign(signedInAs(Role.OWNER), ASSIGN_URI, subcontractorId, tomorrowNine)
                    .expectStatus().isEqualTo(409)
                    .expectBody()
                    .jsonPath("$.errors[0].field").isEqualTo("subcontractorId")
                    .jsonPath("$.errors[0].code").isEqualTo("siteEvaluation.subcontractor.notAssignable")
                    .jsonPath("$.errors[0].message").isEqualTo(
                            "Ce sous-traitant n’est plus disponible. Choisissez un autre sous-traitant.");
        }

        StepVerifier.create(quoteRequests.findQuoteRequestByQuoteRequestId(REQUEST_ID))
                .expectNextMatches(request -> request.getStatus() == QuoteRequestStatus.SUBMITTED)
                .verifyComplete();
    }

    @Test
    void anUnknownRequest_isNotFound() {
        assign(signedInAs(Role.OWNER), "/api/owner/quote-requests/unknown/site-evaluation", camilleId, tomorrowNine)
                .expectStatus().isNotFound();
    }

    @Test
    void withoutAToken_returns401() {
        assign(webTestClient, ASSIGN_URI, camilleId, tomorrowNine).expectStatus().isUnauthorized();
        webTestClient.get().uri(SUBCONTRACTORS_URI).exchange().expectStatus().isUnauthorized();
    }

    @Test
    void client_andSubcontractor_return403() {
        assign(signedInAs(Role.CLIENT), ASSIGN_URI, camilleId, tomorrowNine).expectStatus().isForbidden();
        assign(signedInAs(Role.SUBCONTRACTOR), ASSIGN_URI, camilleId, tomorrowNine).expectStatus().isForbidden();
        signedInAs(Role.CLIENT).get().uri(SUBCONTRACTORS_URI).exchange().expectStatus().isForbidden();
    }

    @Test
    void owner_seesTheActiveSubcontractors_byName() {
        signedInAs(Role.OWNER).get().uri(SUBCONTRACTORS_URI).exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.length()").isEqualTo(3)
                .jsonPath("$[0].fullName").isEqualTo("amélie Côté")
                .jsonPath("$[1].fullName").isEqualTo("Camille Martin")
                .jsonPath("$[1].id").isEqualTo(camilleId)
                .jsonPath("$[2].fullName").isEqualTo("Jules Tremblay")
                .jsonPath("$[0].email").doesNotExist();
    }
}
