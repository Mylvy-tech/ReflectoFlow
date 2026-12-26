package com.mylvy.reflectoflow.PresentationLayer;

import com.mylvy.reflectoflow.DataLayer.Subcontractor.InvitationStatus;
import com.mylvy.reflectoflow.DataLayer.Subcontractor.Subcontractor;
import com.mylvy.reflectoflow.DataLayer.Subcontractor.SubcontractorRepository;
import com.mylvy.reflectoflow.DataLayer.appointment.AppointmentRepository;
import com.mylvy.reflectoflow.DataLayer.project.Project;
import com.mylvy.reflectoflow.DataLayer.project.ProjectRepository;
import com.mylvy.reflectoflow.DataLayer.project.ProjectStatus;
import com.mylvy.reflectoflow.DataLayer.quote.QuoteEntity;
import com.mylvy.reflectoflow.DataLayer.quote.QuoteRepository;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequestRepository;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequestStatus;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.SiteEvaluation;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.SiteEvaluationRepository;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.SiteEvaluationStatus;
import com.mylvy.reflectoflow.DomainClientLayer.ClerkInvitationClient;
import com.mylvy.reflectoflow.TestData;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.mockJwt;
import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.springSecurity;

@SpringBootTest(properties = "app.time-zone=America/Toronto")
@ActiveProfiles("test")
class AppointmentIntegrationTest {
    private record SentQuote(int id, int requestId, int evaluationId) {
        String path() {
            return "/api/client/quotes/" + id;
        }

        String installation() {
            return path() + "/installation";
        }
    }

    private static final LocalDate DAY = LocalDate.of(2098, 7, 7);
    private static final String DASHBOARD = "/api/client/appointments";
    private static final Instant START = DAY.atTime(8, 0).atZone(ZoneId.of("America/Toronto")).toInstant();
    private static final Instant NINE = START.plusSeconds(3600);
    private static final Instant AFTERNOON = DAY.atTime(13, 0).atZone(ZoneId.of("America/Toronto")).toInstant();
    @Autowired ApplicationContext context;
    @Autowired QuoteRequestRepository requests;
    @Autowired SubcontractorRepository subcontractors;
    @Autowired SiteEvaluationRepository evaluations;
    @Autowired QuoteRepository quotes;
    @Autowired ProjectRepository projects;
    @Autowired AppointmentRepository appointments;
    @MockitoBean ClerkInvitationClient clerk;
    private WebTestClient http;
    private WebTestClient client;
    private SentQuote quote;
    private SentQuote other;
    private Subcontractor contractor;

    @BeforeEach
    void setUp() {
        http = WebTestClient.bindToApplicationContext(context).apply(springSecurity()).build();
        client = as("client", "CLIENT");
        when(clerk.findVerifiedEmails("client")).thenReturn(Mono.just(List.of("client@example.org")));
        when(clerk.findVerifiedEmails("other")).thenReturn(Mono.just(List.of("other@example.org")));
        contractor = subcontractors.save(new Subcontractor(null, "Alex", "alex@example.org", "5145551235",
                true, null, InvitationStatus.PENDING, null)).block();
        quote = sentQuote("appointment-first");
        other = sentQuote("appointment-second");
    }

    private SentQuote sentQuote(String reference) {
        var request = TestData.entity(reference, QuoteRequestStatus.QUOTED, TestData.REQUESTED_AT);
        request.setEmail("client@example.org");
        int requestId = requests.save(request).block().getId();
        Instant start = TestData.REQUESTED_AT.plusSeconds(86400);
        Instant end = start.plusSeconds(3600);
        var evaluation = evaluations.save(new SiteEvaluation(null, requestId, contractor.id(), start, end,
                TestData.REQUESTED_AT, SiteEvaluationStatus.COMPLETED, end, null, null, null)).block();
        var saved = quotes.save(new QuoteEntity(null, evaluation.id(), "SENT",
                new BigDecimal("60"), new BigDecimal("40"), new BigDecimal("100"),
                new BigDecimal("0.05"), new BigDecimal("5"), new BigDecimal("0.09975"),
                new BigDecimal("9.98"), new BigDecimal("114.98"), new BigDecimal("4"), new BigDecimal("10"),
                end, end, Instant.parse("2099-01-01T12:00:00Z"), null)).block();
        return new SentQuote(saved.getId(), requestId, evaluation.id());
    }

    @AfterEach
    void cleanUp() {
        for (SentQuote fixture : List.of(quote, other)) {
            projects.findByQuoteId(fixture.id())
                    .flatMap(job -> appointments.findByProjectId(job.id())
                            .flatMap(appointments::delete).then(projects.delete(job)))
                    .then(quotes.deleteById(fixture.id()))
                    .then(evaluations.deleteById(fixture.evaluationId()))
                    .then(requests.deleteById(fixture.requestId()))
                    .block();
        }
        subcontractors.delete(contractor).block();
    }

    @Test
    void dashboardListsOnlyTheClientsInstallationsAndMovesABookedJobToUpcoming() {
        when(clerk.findVerifiedEmails("client")).thenReturn(Mono.just(List.of("another@example.org", " CLIENT@example.org ")));
        approve(quote);
        client.get().uri(DASHBOARD).exchange().expectStatus().isOk().expectBody()
                .jsonPath("$.timeZone").isEqualTo("America/Toronto")
                .jsonPath("$.toSchedule.length()").isEqualTo(1)
                .jsonPath("$.toSchedule[0].quoteId").isEqualTo(quote.id())
                .jsonPath("$.upcoming").isEmpty();

        book(quote.installation(), START).expectStatus().isCreated();
        approve(other);
        client.get().uri(DASHBOARD).exchange().expectStatus().isOk().expectBody()
                .jsonPath("$.upcoming.length()").isEqualTo(1)
                .jsonPath("$.upcoming[0].quoteId").isEqualTo(quote.id())
                .jsonPath("$.upcoming[0].street").isEqualTo("123 Rue Principale")
                .jsonPath("$.upcoming[0].startsAt").isEqualTo(START.toString())
                .jsonPath("$.upcoming[0].email").doesNotExist()
                .jsonPath("$.toSchedule.length()").isEqualTo(1)
                .jsonPath("$.toSchedule[0].quoteId").isEqualTo(other.id())
                .jsonPath("$.past").isEmpty();

        as("other", "CLIENT").get().uri(DASHBOARD).exchange().expectStatus().isOk().expectBody()
                .jsonPath("$.upcoming").isEmpty()
                .jsonPath("$.toSchedule").isEmpty()
                .jsonPath("$.past").isEmpty();
    }

    @Test
    void dashboardRequiresAClientAccount() {
        http.get().uri(DASHBOARD).exchange().expectStatus().isUnauthorized();
        as("client", "OWNER").get().uri(DASHBOARD).exchange().expectStatus().isForbidden();
        as("client", "SUBCONTRACTOR").get().uri(DASHBOARD).exchange().expectStatus().isForbidden();
    }

    @Test
    void onlyTheOwningClientCanScheduleAnAcceptedQuoteWithACreatedJob() {
        http.get().uri(quote.installation()).exchange().expectStatus().isUnauthorized();
        as("client", "OWNER").get().uri(quote.installation()).exchange().expectStatus().isForbidden();
        projects.save(Project.awaitingScheduling(quote.id(), quote.requestId())).block();
        unavailable();
        projects.findByQuoteId(quote.id()).flatMap(projects::delete).block();
        approve(quote);
        as("other", "CLIENT").get().uri(quote.installation()).exchange().expectStatus().isForbidden();
        as("other", "CLIENT").post().uri(quote.installation()).bodyValue(Map.of("startsAt", START))
                .exchange().expectStatus().isForbidden();
        projects.findByQuoteId(quote.id()).flatMap(projects::delete).block();
        unavailable();
    }

    @Test
    void approvalUnlocksWindowsAndConfirmationSavesOneInstallation() {
        approve(quote);
        client.get().uri(quote.installation() + "?date=" + DAY).exchange().expectStatus().isOk()
                .expectBody().jsonPath("$.canSchedule").isEqualTo(true)
                .jsonPath("$.slots.length()").isEqualTo(6)
                .jsonPath("$.slots[0].startsAt").isEqualTo(START.toString())
                .jsonPath("$.slots[1].startsAt").isEqualTo(NINE.toString())
                .jsonPath("$.slots[1].endsAt").isEqualTo(AFTERNOON.toString())
                .jsonPath("$.slots[5].startsAt").isEqualTo(AFTERNOON.toString());
        assertThat(jobStatus(quote)).isEqualTo(ProjectStatus.CREATED);
        client.get().uri(quote.path()).exchange().expectStatus().isOk().expectBody()
                .jsonPath("$.installationScheduled").isEqualTo(false);
        book(quote.installation(), START).expectStatus().isCreated().expectBody()
                .jsonPath("$.type").isEqualTo("INSTALLATION").jsonPath("$.status").isEqualTo("SCHEDULED")
                .jsonPath("$.appointmentId").isNumber()
                .jsonPath("$.serviceAddress.street").isEqualTo("123 Rue Principale")
                .jsonPath("$.serviceAddress.city").isEqualTo("Chambly")
                .jsonPath("$.serviceAddress.province").isEqualTo("QC")
                .jsonPath("$.serviceAddress.postalCode").isEqualTo("J3L 1A1")
                .jsonPath("$.startsAt").isEqualTo(START.toString());
        assertThat(jobStatus(quote)).isEqualTo(ProjectStatus.SCHEDULED);
        client.get().uri(quote.path()).exchange().expectStatus().isOk().expectBody()
                .jsonPath("$.installationScheduled").isEqualTo(true);
        var saved = projects.findByQuoteId(quote.id()).flatMap(job -> appointments.findByProjectId(job.id())).block();
        client.get().uri(quote.installation()).exchange().expectStatus().isOk().expectBody()
                .jsonPath("$.canSchedule").isEqualTo(false)
                .jsonPath("$.booked.appointmentId").isEqualTo(saved.id())
                .jsonPath("$.booked.serviceAddress.street").isEqualTo("123 Rue Principale")
                .jsonPath("$.booked.type").isEqualTo("INSTALLATION")
                .jsonPath("$.booked.status").isEqualTo("SCHEDULED")
                .jsonPath("$.booked.startsAt").isEqualTo(START.toString());
        conflict(quote.installation(), AFTERNOON);
        assertThat(appointments.count().block()).isEqualTo(1);
    }

    @Test
    void fractionalQuoteControlsCalendarBookingAndOverlapWithAnotherQuote() {
        setLabourHours(quote, "2.50");
        setLabourHours(other, "1.00");
        approve(quote);
        approve(other);
        Instant end = NINE.plusSeconds(9000);
        client.get().uri(quote.installation() + "?date=" + DAY).exchange().expectStatus().isOk().expectBody()
                .jsonPath("$.labourHours").isEqualTo(2.5)
                .jsonPath("$.slots.length()").isEqualTo(7)
                .jsonPath("$.slots[1].startsAt").isEqualTo(NINE.toString())
                .jsonPath("$.slots[1].endsAt").isEqualTo(end.toString())
                .jsonPath("$.slots[6].startsAt").isEqualTo(AFTERNOON.plusSeconds(3600).toString());
        conflict(quote.installation(), AFTERNOON.plusSeconds(7200));
        book(quote.installation(), NINE).expectStatus().isCreated().expectBody()
                .jsonPath("$.endsAt").isEqualTo(end.toString());
        client.get().uri(quote.installation()).exchange().expectBody()
                .jsonPath("$.booked.endsAt").isEqualTo(end.toString());
        client.get().uri(other.installation() + "?date=" + DAY).exchange().expectBody()
                .jsonPath("$.slots.length()").isEqualTo(6)
                .jsonPath("$.slots[0].endsAt").isEqualTo(NINE.toString())
                .jsonPath("$.slots[1].startsAt").isEqualTo(START.plusSeconds(4 * 3600).toString());
        conflict(other.installation(), NINE.plusSeconds(7200));
        book(other.installation(), START).expectStatus().isCreated().expectBody()
                .jsonPath("$.endsAt").isEqualTo(NINE.toString());
    }

    @Test
    void quoteLongerThanOneWorkdayCannotBeBookedAsAShorterVisit() {
        setLabourHours(quote, "9.50");
        approve(quote);
        client.get().uri(quote.installation()).exchange().expectStatus().isOk().expectBody()
                .jsonPath("$.canSchedule").isEqualTo(false)
                .jsonPath("$.labourHours").isEqualTo(9.5)
                .jsonPath("$.slots").isEmpty();
        conflict(quote.installation(), START);
        assertThat(jobStatus(quote)).isEqualTo(ProjectStatus.CREATED);
        assertThat(appointments.count().block()).isZero();
    }

    private void setLabourHours(SentQuote fixture, String hours) {
        var saved = quotes.findById(fixture.id()).block();
        saved.setLabourHours(new BigDecimal(hours));
        quotes.save(saved).block();
    }

    @Test
    void pastOffGridWeekendAndStaleSelectionsLeaveTheJobOpen() {
        approve(quote);
        approve(other);
        conflict(quote.installation(), Instant.EPOCH);
        conflict(quote.installation(), START.plusSeconds(60));
        conflict(quote.installation(), DAY.with(java.time.DayOfWeek.SUNDAY).atTime(8, 0).atZone(ZoneId.of("America/Toronto")).toInstant());
        assertThat(appointments.count().block()).isZero();
        client.get().uri(quote.installation() + "?date=" + DAY).exchange().expectBody()
                .jsonPath("$.slots[0].startsAt").isEqualTo(START.toString());
        book(other.installation(), START).expectStatus().isCreated();
        conflict(quote.installation(), START);
        conflict(quote.installation(), NINE);
        assertThat(appointments.count().block()).isEqualTo(1);
        assertThat(jobStatus(quote)).isEqualTo(ProjectStatus.CREATED);
        client.get().uri(quote.installation() + "?date=" + DAY).exchange().expectBody()
                .jsonPath("$.slots.length()").isEqualTo(2)
                .jsonPath("$.slots[0].startsAt").isEqualTo(START.plusSeconds(4 * 3600).toString())
                .jsonPath("$.slots[1].startsAt").isEqualTo(AFTERNOON.toString());
    }

    @Test
    void bookingAtNineBlocksOverlapsAndAllowsAnotherInstallationAtOne() {
        approve(quote);
        approve(other);
        book(quote.installation(), NINE).expectStatus().isCreated().expectBody()
                .jsonPath("$.startsAt").isEqualTo(NINE.toString())
                .jsonPath("$.endsAt").isEqualTo(AFTERNOON.toString());
        conflict(other.installation(), START);
        conflict(other.installation(), START.plusSeconds(4 * 3600));
        client.get().uri(other.installation() + "?date=" + DAY).exchange().expectBody()
                .jsonPath("$.slots.length()").isEqualTo(1)
                .jsonPath("$.slots[0].startsAt").isEqualTo(AFTERNOON.toString());
        book(other.installation(), AFTERNOON).expectStatus().isCreated();
    }

    @Test
    void concurrentBookingsForTheSameWindowLeaveOneJobOpen() {
        assertOnlyOneBookingSucceeds(START);
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3})
    @EnabledIfEnvironmentVariable(named = "SPRING_R2DBC_URL", matches = "r2dbc:postgresql:.*")
    void concurrentOverlappingBookingsLeaveOneJobOpen(int hoursApart) {
        assertOnlyOneBookingSucceeds(START.plusSeconds(hoursApart * 3600L));
    }

    private void assertOnlyOneBookingSucceeds(Instant secondStart) {
        approve(quote);
        approve(other);
        var first = CompletableFuture.supplyAsync(() -> bookStatus(quote.installation(), START));
        var second = CompletableFuture.supplyAsync(() -> bookStatus(other.installation(), secondStart));
        assertThat(List.of(first.join(), second.join())).containsExactlyInAnyOrder(201, 409);
        assertThat(List.of(jobStatus(quote), jobStatus(other))).containsExactlyInAnyOrder(ProjectStatus.SCHEDULED, ProjectStatus.CREATED);
        assertThat(appointments.count().block()).isEqualTo(1);
    }

    @Test
    void concurrentBackToBackBookingsCanBothSucceed() {
        approve(quote);
        approve(other);
        var first = CompletableFuture.supplyAsync(() -> bookStatus(quote.installation(), NINE));
        var second = CompletableFuture.supplyAsync(() -> bookStatus(other.installation(), AFTERNOON));
        assertThat(List.of(first.join(), second.join())).containsExactly(201, 201);
        assertThat(appointments.count().block()).isEqualTo(2);
    }

    @Test
    void concurrentBookingsForTheSameJobSaveOnlyOneWindow() {
        approve(quote);
        var first = CompletableFuture.supplyAsync(() -> bookStatus(quote.installation(), START));
        var second = CompletableFuture.supplyAsync(() -> bookStatus(quote.installation(), AFTERNOON));
        assertThat(List.of(first.join(), second.join())).containsExactlyInAnyOrder(201, 409);
        assertThat(jobStatus(quote)).isEqualTo(ProjectStatus.SCHEDULED);
        assertThat(appointments.count().block()).isEqualTo(1);
    }

    private int bookStatus(String path, Instant start) {
        return book(path, start).expectBody().returnResult().getStatus().value();
    }

    private WebTestClient as(String subject, String role) {
        return http.mutateWith(mockJwt().jwt(jwt -> jwt.subject(subject))
                .authorities(new SimpleGrantedAuthority("ROLE_" + role)));
    }

    private void approve(SentQuote quote) {
        client.post().uri(quote.path() + "/approval").exchange().expectStatus().isOk();
    }

    private WebTestClient.ResponseSpec book(String path, Instant start) {
        return client.post().uri(path).bodyValue(Map.of("startsAt", start)).exchange();
    }

    private void conflict(String path, Instant start) {
        book(path, start).expectStatus().isEqualTo(409).expectBody()
                .jsonPath("$.code").isEqualTo("appointment.unavailable");
    }

    private void unavailable() {
        client.get().uri(quote.installation() + "?date=" + DAY).exchange().expectStatus().isOk().expectBody()
                .jsonPath("$.canSchedule").isEqualTo(false).jsonPath("$.slots").isEmpty();
        conflict(quote.installation(), START);
        assertThat(appointments.count().block()).isZero();
    }

    private ProjectStatus jobStatus(SentQuote fixture) {
        return projects.findByQuoteId(fixture.id()).map(Project::status).block();
    }
}
