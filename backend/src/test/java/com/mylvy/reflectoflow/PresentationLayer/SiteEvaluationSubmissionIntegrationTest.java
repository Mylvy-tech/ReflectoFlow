package com.mylvy.reflectoflow.PresentationLayer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.mockJwt;
import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.springSecurity;

import com.mylvy.reflectoflow.BusinessLayer.QuoteService;
import com.mylvy.reflectoflow.BusinessLayer.SiteEvaluationService;
import com.mylvy.reflectoflow.DataLayer.Subcontractor.InvitationStatus;
import com.mylvy.reflectoflow.DataLayer.Subcontractor.Subcontractor;
import com.mylvy.reflectoflow.DataLayer.Subcontractor.SubcontractorRepository;
import com.mylvy.reflectoflow.DataLayer.quote.QuoteCalculationFailureRepository;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequestRepository;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.QuoteFilmType;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.SiteEvaluation;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.SiteEvaluationRepository;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.WindowMeasurement;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.WindowMeasurementRepository;
import com.mylvy.reflectoflow.Exceptions.Exceptions.QuoteCalculationException;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.QuoteSummaryResponseDTO;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.SiteEvaluationSubmissionRequest;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.WindowMeasurementRequestDto;
import com.mylvy.reflectoflow.TestData;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;
import reactor.core.publisher.Sinks;
import reactor.test.publisher.PublisherProbe;
import reactor.util.context.Context;

@SpringBootTest(properties = "spring.r2dbc.url=r2dbc:h2:mem:///site_evaluation_submission;DB_CLOSE_DELAY=-1;"
        + "DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE")
@ActiveProfiles("test")
class SiteEvaluationSubmissionIntegrationTest {

    private static final String SUBJECT = "user_assigned_subcontractor";
    private static final String VALID_DRAFT = """
            {"windowMeasurements":[
                {"width":132.5,"height":80,"quantity":2,"lengthUnit":"cm","recommendedFilm":"APPEARANCE"},
                {"width":125,"height":65,"quantity":1,"lengthUnit":"cm","recommendedFilm":"SOLAR","materialAmount":1.5,"materialUnit":"m²"}
            ],"expectedWorkHours":2.5,"installationDifficulty":"Ladder","siteNotes":"Use the side door."}
            """;

    @Autowired
    private ApplicationContext context;

    @Autowired
    private SiteEvaluationRepository siteEvaluations;

    @Autowired
    private QuoteRequestRepository quoteRequests;

    @Autowired
    private SubcontractorRepository subcontractors;

    @Autowired
    private WindowMeasurementRepository windows;

    @Autowired
    private QuoteCalculationFailureRepository quoteCalculationFailures;

    @Autowired
    private SiteEvaluationService siteEvaluationService;

    @MockitoBean
    private QuoteService quoteService;

    private WebTestClient webTestClient;
    private SiteEvaluation evaluation;

    @BeforeEach
    void setUp() {
        webTestClient = WebTestClient.bindToApplicationContext(context)
                .apply(springSecurity())
                .build();

        quoteCalculationFailures.deleteAll().block();
        siteEvaluations.deleteAll().block();
        quoteRequests.deleteAll().block();
        subcontractors.deleteAll().block();

        Subcontractor assignee = subcontractors.save(
                new Subcontractor(
                        null,
                        "Camille Martin",
                        "camille@example.com",
                        "5145550100",
                        true,
                        SUBJECT,
                        InvitationStatus.SENT,
                        "inv_camille"
                )
        ).block();

        int quoteRequestId = quoteRequests.save(
                TestData.entity("request-for-evaluation")
        ).block().getId();

        Instant start = Instant.parse("2027-01-12T14:00:00Z");

        evaluation = siteEvaluations.save(
                TestData.assignedEvaluation(
                        quoteRequestId,
                        assignee.id(),
                        start,
                        start.plusSeconds(3600),
                        start.minusSeconds(86400)
                )
        ).block();
    }

    @Test
    void rejectsMissingAndNonpositiveDetailsThenCommitsTheCorrectedEvaluationBeforeCalculatingOnce() {
        WindowMeasurement previous = windows.save(
                new WindowMeasurement(
                        null,
                        evaluation.id(),
                        "Original window",
                        new BigDecimal("100.00"),
                        new BigDecimal("80.00"),
                        1,
                        null,
                        QuoteFilmType.PRIVACY,
                        null,
                        null
                )
        ).block();

        submitAs(SUBJECT, "ROLE_SUBCONTRACTOR", """
                {"windowMeasurements":[
                    {"width":132.5,"height":80,"quantity":2,"lengthUnit":"cm","recommendedFilm":"APPEARANCE"},
                    {"location":"Side entrance","height":80,"lengthUnit":"cm"}
                ],"installationDifficulty":"Requires an extension ladder","siteNotes":"Use the side door."}
                """)
                .expectStatus().isBadRequest()
                .expectBody().json("""
                        {"errors":[
                            {"field":"windowMeasurements[1].width","message":"Enter the width."},
                            {"field":"windowMeasurements[1].quantity","message":"Enter a quantity."},
                            {"field":"windowMeasurements[1].recommendedFilm","message":"Choose a recommended film."},
                            {"field":"expectedWorkHours","message":"Enter the expected work time in hours."}
                        ]}
                        """);

        assertIncompleteWithoutCalculation(previous);

        submitAs(SUBJECT, "ROLE_SUBCONTRACTOR", VALID_DRAFT
                .replace("132.5", "0")
                .replace("\"height\":65", "\"height\":-5")
                .replace("\"quantity\":1", "\"quantity\":0"))
                .expectStatus().isBadRequest()
                .expectBody().json("""
                        {"errors":[
                            {"field":"windowMeasurements[0].width","message":"Enter a width greater than 0."},
                            {"field":"windowMeasurements[1].height","message":"Enter a height greater than 0."},
                            {"field":"windowMeasurements[1].quantity","message":"Whole number greater than 0."}
                        ]}
                        """);

        assertIncompleteWithoutCalculation(previous);

        submitAs(SUBJECT, "ROLE_SUBCONTRACTOR", VALID_DRAFT
                .replace("132.5", "132.501")
                .replace("\"expectedWorkHours\":2.5", "\"expectedWorkHours\":2.501"))
                .expectStatus().isBadRequest()
                .expectBody().json("""
                        {"errors":[
                            {"field":"windowMeasurements[0].width","message":"Enter the width with no more than two decimal places."},
                            {"field":"expectedWorkHours","message":"Enter the work time with no more than two decimal places."}
                        ]}
                        """);

        assertIncompleteWithoutCalculation(previous);

        when(quoteService.calculateQuote(evaluation.id())).thenReturn(Mono.defer(() ->
                siteEvaluations.findById(evaluation.id()).flatMap(saved ->
                        windows.findAllBySiteEvaluationIdOrderById(evaluation.id())
                                .map(WindowMeasurement::getRecommendedFilm)
                                .map(Enum::name)
                                .collectList()
                                .map(films -> {
                                    assertThat(films).containsExactly("APPEARANCE", "SOLAR");
                                    assertThat(saved.status().name()).isEqualTo("COMPLETED");
                                    assertThat(saved.completedAt()).isNotNull();
                                    assertThat(saved.expectedWorkHours()).isEqualByComparingTo("2.50");
                                    assertThat(saved.installationDifficulty()).isEqualTo("Ladder");
                                    assertThat(saved.siteNotes()).isEqualTo("Use the side door.");

                                    return new QuoteSummaryResponseDTO(
                                            12,
                                            new BigDecimal("148.75"),
                                            "DRAFT"
                                    );
                                })).contextWrite(ignored -> Context.empty())));

        submitAs(SUBJECT, "ROLE_SUBCONTRACTOR", VALID_DRAFT)
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.outcome").isEqualTo("SAVED_QUOTE_READY")
                .jsonPath("$.completedAt").exists()
                .jsonPath("$.draftQuote.quoteId").isEqualTo(12);

        submitAs(SUBJECT, "ROLE_SUBCONTRACTOR", VALID_DRAFT)
                .expectStatus().isNotFound();

        assertThat(windowCount()).isEqualTo(2);
        verify(quoteService).calculateQuote(evaluation.id());
    }

    @Test
    void refusesUnauthorisedSubmissionAndKeepsCompletionWhenCalculationFails() {
        submitAs(SUBJECT, "ROLE_OWNER", VALID_DRAFT)
                .expectStatus().isForbidden();

        subcontractors.save(
                new Subcontractor(
                        null,
                        "Jules Martin",
                        "jules@example.com",
                        "5145550111",
                        true,
                        "user_jules",
                        InvitationStatus.SENT,
                        "inv_jules"
                )
        ).block();

        submitAs("user_jules", "ROLE_SUBCONTRACTOR", VALID_DRAFT)
                .expectStatus().isNotFound();

        verifyNoInteractions(quoteService);

        when(quoteService.calculateQuote(anyInt()))
                .thenReturn(Mono.error(new QuoteCalculationException(
                        "MISSING_FILM_PRICE",
                        "SOLAR",
                        "No configured price for film type: SOLAR"
                )));

        var submitResult = submitAs(SUBJECT, "ROLE_SUBCONTRACTOR", VALID_DRAFT)
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.outcome").isEqualTo("SAVED_QUOTE_FAILED")
                .jsonPath("$.completedAt").exists()
                .jsonPath("$.draftQuote").isEmpty()
                .returnResult();

        String completedAtFromSubmit = com.jayway.jsonpath.JsonPath.read(
                new String(submitResult.getResponseBodyContent(), StandardCharsets.UTF_8),
                "$.completedAt"
        );

        SiteEvaluation reloadedEvaluation = siteEvaluations.findById(evaluation.id()).block();
        assertThat(reloadedEvaluation).isNotNull();
        assertThat(reloadedEvaluation.status().name()).isEqualTo("COMPLETED");
        assertThat(reloadedEvaluation.completedAt()).isNotNull();
        assertThat(windowCount()).isEqualTo(2);

        webTestClient.mutateWith(
                        mockJwt().jwt(jwt -> jwt.subject(SUBJECT))
                                .authorities(new SimpleGrantedAuthority("ROLE_SUBCONTRACTOR"))
                )
                .get()
                .uri("/api/site-evaluations/{siteEvaluationId}", evaluation.id())
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.status").isEqualTo("COMPLETED")
                .jsonPath("$.completedAt").value(actual ->
                        assertThat(Instant.parse(actual.toString()))
                                .isEqualTo(Instant.parse(completedAtFromSubmit)))
                .jsonPath("$.completedRecord.quoteOutcome.status").isEqualTo("CALCULATION_FAILED")
                .jsonPath("$.completedRecord.quoteOutcome.failureCode").isEqualTo("MISSING_FILM_PRICE")
                .jsonPath("$.completedRecord.quoteOutcome.failureDetail").isEqualTo("SOLAR");
    }

    @Test
    void quoteCalculationContinuesAfterTheSubcontractorDisconnects() {
        var calculationStarted = Sinks.<Void>one();
        var quoteResult = Sinks.<QuoteSummaryResponseDTO>one();
        var calculation = PublisherProbe.of(quoteResult.asMono());

        when(quoteService.calculateQuote(evaluation.id())).thenReturn(
                calculation.mono()
                        .doOnRequest(demand -> calculationStarted.tryEmitEmpty())
        );

        var window = new WindowMeasurementRequestDto(
                "Living room",
                new BigDecimal("132.5"),
                new BigDecimal("80"),
                "cm",
                BigDecimal.ONE,
                null,
                "SOLAR",
                null,
                null
        );

        var request = new SiteEvaluationSubmissionRequest(
                List.of(window),
                "Ladder",
                new BigDecimal("2.5"),
                "Use the side door."
        );

        var submission = siteEvaluationService
                .submitSiteEvaluation(evaluation.id(), SUBJECT, request)
                .subscribe();

        try {
            calculationStarted.asMono().block(Duration.ofSeconds(5));
        } finally {
            submission.dispose();

            quoteResult.tryEmitValue(
                    new QuoteSummaryResponseDTO(
                            12,
                            new BigDecimal("148.75"),
                            "DRAFT"
                    )
            );
        }

        calculation.assertWasNotCancelled();
        verify(quoteService).calculateQuote(evaluation.id());

        webTestClient.mutateWith(
                        mockJwt().jwt(jwt -> jwt.subject(SUBJECT))
                                .authorities(new SimpleGrantedAuthority("ROLE_SUBCONTRACTOR"))
                )
                .get()
                .uri("/api/site-evaluations/{siteEvaluationId}", evaluation.id())
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.status").isEqualTo("COMPLETED");
    }

    private long windowCount() {
        return windows.findAllBySiteEvaluationIdOrderById(evaluation.id())
                .count()
                .block();
    }

    private void assertIncompleteWithoutCalculation(WindowMeasurement previous) {
        assertThat(siteEvaluations.findById(evaluation.id()).block())
                .isEqualTo(evaluation);

        assertThat(
                windows.findAllBySiteEvaluationIdOrderById(evaluation.id())
                        .collectList()
                        .block()
        ).containsExactly(previous);

        verifyNoInteractions(quoteService);
    }

    private WebTestClient.ResponseSpec submitAs(String subject, String authority, String payload) {
        return webTestClient.mutateWith(
                        mockJwt().jwt(jwt -> jwt.subject(subject))
                                .authorities(new SimpleGrantedAuthority(authority))
                )
                .patch()
                .uri("/api/site-evaluations/{siteEvaluationId}", evaluation.id())
                .header("Accept-Language", "en")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(payload)
                .exchange();
    }
}