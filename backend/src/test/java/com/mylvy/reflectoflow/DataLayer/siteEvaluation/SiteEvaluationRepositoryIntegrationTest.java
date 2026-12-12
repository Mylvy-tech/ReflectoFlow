package com.mylvy.reflectoflow.DataLayer.siteEvaluation;

import com.mylvy.reflectoflow.DataLayer.Subcontractor.InvitationStatus;
import com.mylvy.reflectoflow.DataLayer.Subcontractor.Subcontractor;
import com.mylvy.reflectoflow.DataLayer.Subcontractor.SubcontractorRepository;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequest;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequestRepository;
import com.mylvy.reflectoflow.DataLayer.subcontractorNotification.SubcontractorNotificationRepository;
import com.mylvy.reflectoflow.TestData;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;
import reactor.test.StepVerifier;

@SpringBootTest(properties = "spring.r2dbc.url=r2dbc:h2:mem:///site_evaluation_test;DB_CLOSE_DELAY=-1;"
        + "DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE")
@ActiveProfiles("test")
class SiteEvaluationRepositoryIntegrationTest {

    private static final Instant NINE = Instant.parse("2027-01-15T14:00:00Z");
    private static final Instant ELEVEN = Instant.parse("2027-01-15T16:00:00Z");

    @Autowired
    private SiteEvaluationRepository siteEvaluations;

    @Autowired
    private SubcontractorNotificationRepository notifications;

    @Autowired
    private QuoteRequestRepository quoteRequests;

    @Autowired
    private SubcontractorRepository subcontractors;

    private int requestId;
    private int otherRequestId;
    private int subcontractorId;
    private int otherSubcontractorId;

    @BeforeEach
    void setUp() {
        notifications.deleteAll().block();
        siteEvaluations.deleteAll().block();
        quoteRequests.deleteAll().block();
        subcontractors.deleteAll().block();
        requestId = saveRequest("request-1");
        otherRequestId = saveRequest("request-2");
        subcontractorId = saveSubcontractor("camille@example.com");
        otherSubcontractorId = saveSubcontractor("jules@example.com");
        siteEvaluations.save(SiteEvaluation.newAssignment(requestId, subcontractorId, NINE, ELEVEN, NINE)).block();
    }

    private int saveRequest(String publicId) {
        QuoteRequest saved = quoteRequests.save(TestData.entity(publicId)).block();
        return saved.getId();
    }

    private int saveSubcontractor(String email) {
        Subcontractor saved = subcontractors.save(new Subcontractor(
                null, "Camille Martin", email, "5145550100", true, null, InvitationStatus.SENT, "inv_" + email)).block();
        return saved.id();
    }

    private StepVerifier.FirstStep<Boolean> isBooked(int subcontractor, String startsAt, String endsAt) {
        return StepVerifier.create(siteEvaluations.existsBySubcontractorIdAndStartsAtBeforeAndEndsAtAfter(
                subcontractor, Instant.parse(endsAt), Instant.parse(startsAt)));
    }

    @Test
    void aTimeThatOverlaps_isBooked() {
        isBooked(subcontractorId, "2027-01-15T15:00:00Z", "2027-01-15T17:00:00Z").expectNext(true).verifyComplete();
        isBooked(subcontractorId, "2027-01-15T13:00:00Z", "2027-01-15T15:00:00Z").expectNext(true).verifyComplete();
        isBooked(subcontractorId, "2027-01-15T14:00:00Z", "2027-01-15T16:00:00Z").expectNext(true).verifyComplete();
    }

    @Test
    void aTimeThatStartsWhenTheOtherEnds_isFree() {
        isBooked(subcontractorId, "2027-01-15T16:00:00Z", "2027-01-15T18:00:00Z").expectNext(false).verifyComplete();
        isBooked(subcontractorId, "2027-01-15T12:00:00Z", "2027-01-15T14:00:00Z").expectNext(false).verifyComplete();
    }

    @Test
    void anotherSubcontractor_isFreeAtTheSameTime() {
        isBooked(otherSubcontractorId, "2027-01-15T14:00:00Z", "2027-01-15T16:00:00Z").expectNext(false).verifyComplete();
    }

    @Test
    void aRequestCanHaveOnlyOneSiteEvaluation() {
        StepVerifier.create(siteEvaluations.save(
                        SiteEvaluation.newAssignment(requestId, otherSubcontractorId, ELEVEN, ELEVEN.plusSeconds(7200), NINE)))
                .expectError(DataIntegrityViolationException.class)
                .verify();
    }

    @Test
    void anotherRequest_canBeEvaluatedByTheSameSubcontractorLater() {
        StepVerifier.create(siteEvaluations.save(
                        SiteEvaluation.newAssignment(otherRequestId, subcontractorId, ELEVEN, ELEVEN.plusSeconds(7200), NINE)))
                .expectNextCount(1)
                .verifyComplete();
    }
}
