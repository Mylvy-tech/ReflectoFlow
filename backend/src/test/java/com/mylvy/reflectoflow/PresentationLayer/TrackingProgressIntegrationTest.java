package com.mylvy.reflectoflow.PresentationLayer;

import com.mylvy.reflectoflow.BusinessLayer.TrackingLinkService;
import com.mylvy.reflectoflow.DataLayer.Subcontractor.InvitationStatus;
import com.mylvy.reflectoflow.DataLayer.Subcontractor.Subcontractor;
import com.mylvy.reflectoflow.DataLayer.Subcontractor.SubcontractorRepository;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequest;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequestRepository;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.SiteEvaluation;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.SiteEvaluationRepository;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.SiteEvaluationStatus;
import com.mylvy.reflectoflow.TestData;
import java.time.Instant;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.test.StepVerifier;

// US-28: GET /api/tracking/{token} for each step, through the real API and database
@SpringBootTest(properties = "spring.r2dbc.url=r2dbc:h2:mem:///tracking_progress;DB_CLOSE_DELAY=-1;"
        + "DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE")
@ActiveProfiles("test")
class TrackingProgressIntegrationTest {

    private static final Instant ASSIGNED_AT = Instant.parse("2026-11-03T15:00:00Z");
    private static final Instant STARTS_AT = Instant.parse("2026-11-10T14:00:00Z");
    private static final Instant COMPLETED_AT = Instant.parse("2026-11-10T16:30:00Z");
    // Created on Monday, sent on Friday, valid 30 days (review of PR #33)
    private static final Instant QUOTE_CREATED_AT = Instant.parse("2026-11-16T14:00:00Z");
    private static final Instant SENT_AT = Instant.parse("2026-11-20T15:00:00Z");
    private static final Instant EXPIRES_AT = Instant.parse("2026-12-20T15:00:00Z");

    @Autowired
    private ApplicationContext context;

    @Autowired
    private QuoteRequestRepository quoteRequests;

    @Autowired
    private SubcontractorRepository subcontractors;

    @Autowired
    private SiteEvaluationRepository siteEvaluations;

    @Autowired
    private TrackingLinkService trackingLinkService;

    @Autowired
    private DatabaseClient database;

    private WebTestClient webTestClient;
    private QuoteRequest request;
    private String token;

    @BeforeEach
    void setUp() {
        webTestClient = WebTestClient.bindToApplicationContext(context).build();
        cleanUp();
        request = quoteRequests.save(TestData.entity("tracked-request")).block();
        token = trackingLinkService.createLink(request).block();
    }

    // Quotes first: they point to the evaluations (the lines and windows go with them)
    @AfterEach
    void cleanUp() {
        database.sql("DELETE FROM quotes").then().block();
        siteEvaluations.deleteAll().block();
        quoteRequests.deleteAll().block();
        subcontractors.deleteAll().block();
    }

    private SiteEvaluation scheduleEvaluation(SiteEvaluationStatus status, Instant completedAt) {
        Subcontractor subcontractor = subcontractors.save(new Subcontractor(null, "Camille Martin",
                "camille@example.com", "5145550100", true, "user_camille", InvitationStatus.SENT, "inv_1")).block();
        return siteEvaluations.save(new SiteEvaluation(null, request.getId(), subcontractor.id(), STARTS_AT,
                STARTS_AT.plusSeconds(7200), ASSIGNED_AT, status, completedAt, null, null, null)).block();
    }

    // A quote of 1 line (2 m² of SOLAR at 100 $) + 150 $ of labour, with the Quebec taxes.
    // A SENT quote gets its sent and expiry dates, like US-17 will set them.
    private void saveQuote(SiteEvaluation evaluation, String status) {
        boolean sent = "SENT".equals(status);
        Integer windowId = database.sql("""
                        INSERT INTO windows (site_evaluation_id, location, width_cm, height_cm, quantity, film_type)
                        VALUES (:evaluation, 'Living room', 200, 100, 1, 'SOLAR')
                        """)
                .bind("evaluation", evaluation.id())
                .filter(statement -> statement.returnGeneratedValues("id"))
                .map(row -> row.get("id", Integer.class)).one().block();
        DatabaseClient.GenericExecuteSpec insertQuote = database.sql("""
                        INSERT INTO quotes (site_evaluation_id, status, material_amount, labour_amount, subtotal,
                                            gst_amount, qst_amount, total_amount, labour_hours, hourly_rate,
                                            created_at, sent_at, expires_at)
                        VALUES (:evaluation, :status, 200.00, 150.00, 350.00, 17.50, 34.91, 402.41, 2.00, 75.00,
                                :created, :sent, :expires)
                        """)
                .bind("evaluation", evaluation.id())
                .bind("status", status)
                .bind("created", QUOTE_CREATED_AT);
        insertQuote = sent
                ? insertQuote.bind("sent", SENT_AT).bind("expires", EXPIRES_AT)
                : insertQuote.bindNull("sent", Instant.class).bindNull("expires", Instant.class);
        Integer quoteId = insertQuote
                .filter(statement -> statement.returnGeneratedValues("id"))
                .map(row -> row.get("id", Integer.class)).one().block();
        database.sql("""
                        INSERT INTO quote_lines (quote_id, window_id, film_type, area_sqm, price_per_sqm, line_total)
                        VALUES (:quote, :window, 'SOLAR', 2.0000, 100.00, 200.00)
                        """)
                .bind("quote", quoteId)
                .bind("window", windowId)
                .then().block();
    }

    private WebTestClient.BodyContentSpec track() {
        return webTestClient.get().uri("/api/tracking/{token}", token).exchange()
                .expectStatus().isOk()
                .expectBody();
    }

    // AC 1. Fails if a new request is not "received" or has no date of last change.
    @Test
    void newRequest_isReceived() {
        track()
                .jsonPath("$.step").isEqualTo("RECEIVED")
                .jsonPath("$.lastChangedAt").isEqualTo(TestData.REQUESTED_AT.toString())
                .jsonPath("$.evaluationStartsAt").isEmpty()
                .jsonPath("$.quote").isEmpty();
    }

    // AC 2. Fails if the appointment the Owner scheduled is not on the page.
    @Test
    void scheduledEvaluation_showsItsDateAndTime() {
        scheduleEvaluation(SiteEvaluationStatus.IN_PROGRESS, null);

        track()
                .jsonPath("$.step").isEqualTo("EVALUATION_SCHEDULED")
                .jsonPath("$.evaluationStartsAt").isEqualTo(STARTS_AT.toString())
                .jsonPath("$.lastChangedAt").isEqualTo(ASSIGNED_AT.toString());
    }

    // AC 4. Fails if a draft quote sends any amount to the browser.
    @Test
    void draftQuote_isBeingPrepared_andNoAmountLeavesTheServer() {
        saveQuote(scheduleEvaluation(SiteEvaluationStatus.COMPLETED, COMPLETED_AT), "DRAFT");

        track()
                .jsonPath("$.step").isEqualTo("QUOTE_IN_PREPARATION")
                .jsonPath("$.quote").isEmpty()
                .jsonPath("$..totalAmount").isEmpty()
                .jsonPath("$..lineTotal").isEmpty();
    }

    // AC 1 and AC 3. Fails if a line, a tax, the total or the expiry date of the sent quote is missing,
    // or if the last change is when the quote was created (Monday) instead of sent (Friday).
    @Test
    void sentQuote_showsItsLinesTotalsAndExpiry_andChangedWhenSent() {
        saveQuote(scheduleEvaluation(SiteEvaluationStatus.COMPLETED, COMPLETED_AT), "SENT");

        track()
                .jsonPath("$.step").isEqualTo("QUOTE_SENT")
                .jsonPath("$.lastChangedAt").isEqualTo(SENT_AT.toString())
                .jsonPath("$.quote.sentAt").isEqualTo(SENT_AT.toString())
                .jsonPath("$.quote.expiresAt").isEqualTo(EXPIRES_AT.toString())
                .jsonPath("$.quote.lines.length()").isEqualTo(1)
                .jsonPath("$.quote.lines[0].filmType").isEqualTo("SOLAR")
                .jsonPath("$.quote.lines[0].lineTotal").isEqualTo(200.00)
                .jsonPath("$.quote.labourAmount").isEqualTo(150.00)
                .jsonPath("$.quote.subtotal").isEqualTo(350.00)
                .jsonPath("$.quote.gstAmount").isEqualTo(17.50)
                .jsonPath("$.quote.qstAmount").isEqualTo(34.91)
                .jsonPath("$.quote.totalAmount").isEqualTo(402.41);
    }

    // V11: a quote cannot be SENT without its sent and expiry dates. Fails if the database accepts one,
    // which would let US-17 send a quote the tracking page cannot date.
    @Test
    void theDatabase_refusesASentQuoteWithoutItsDates() {
        SiteEvaluation evaluation = scheduleEvaluation(SiteEvaluationStatus.COMPLETED, COMPLETED_AT);

        StepVerifier.create(database.sql("""
                                INSERT INTO quotes (site_evaluation_id, status, material_amount, labour_amount,
                                                    subtotal, gst_amount, qst_amount, total_amount, labour_hours,
                                                    hourly_rate)
                                VALUES (:evaluation, 'SENT', 200.00, 150.00, 350.00, 17.50, 34.91, 402.41, 2.00,
                                        75.00)
                                """)
                        .bind("evaluation", evaluation.id())
                        .then())
                .expectError(org.springframework.dao.DataIntegrityViolationException.class)
                .verify();
    }

    // US-27 AC 2 still holds with the new fields. Fails if a contact detail appears in the answer.
    @Test
    void theAnswer_neverHasTheContactDetails() {
        saveQuote(scheduleEvaluation(SiteEvaluationStatus.COMPLETED, COMPLETED_AT), "SENT");

        String body = new String(track().returnResult().getResponseBody());
        StepVerifier.create(quoteRequests.findById(request.getId()))
                .assertNext(saved -> org.assertj.core.api.Assertions.assertThat(body)
                        .doesNotContain(saved.getEmail(), saved.getPhone(), saved.getName(), "Living room"))
                .verifyComplete();
    }
}
