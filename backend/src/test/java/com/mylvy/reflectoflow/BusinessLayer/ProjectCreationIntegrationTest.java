package com.mylvy.reflectoflow.BusinessLayer;

import java.time.Duration;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.reactive.TransactionalOperator;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.publisher.Signal;
import reactor.core.publisher.SignalType;
import reactor.core.scheduler.Schedulers;
import reactor.test.StepVerifier;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class ProjectCreationIntegrationTest {
    private static final int QUOTE_ID = 573;
    private static final String QUOTE_REFERENCE = Integer.toString(QUOTE_ID);
    private static final String REQUEST_ID = "request-573";
    private static final Duration TIMEOUT = Duration.ofSeconds(15);

    @Autowired DatabaseClient database;
    @Autowired ProjectService projects;
    @Autowired TransactionalOperator transactions;

    @BeforeEach
    void seedQuote() {
        transactions.transactional(database.sql("""
                INSERT INTO quote_requests (id,quote_request_id,name,email,phone,street,city,province,postal_code,
                    project_type,requested_window_count,requested_at,status)
                VALUES (:id,:requestId,'Sophie Amelin','client@example.org','5145551234','123 Main','Montreal',
                    'QC','H1A 1A1','RESIDENTIAL',1,NOW(),'QUOTED')
                """).bind("id", QUOTE_ID).bind("requestId", REQUEST_ID).then()
                .then(database.sql("""
                        INSERT INTO subcontractors (id,full_name,email,phone,active,invitation_status)
                        VALUES (:id,'Alex','project-atomicity@example.org','5145551235',TRUE,'PENDING')
                        """).bind("id", QUOTE_ID).then())
                .then(database.sql("""
                        INSERT INTO site_evaluations (id,quote_request_id,subcontractor_id,starts_at,ends_at,assigned_at,status)
                        VALUES (:id,:id,:id,'2026-01-01 09:00:00','2026-01-01 10:00:00',NOW(),'COMPLETED')
                        """).bind("id", QUOTE_ID).then())
                .then(database.sql("""
                        INSERT INTO quotes (id,site_evaluation_id,status,material_amount,labour_amount,subtotal,
                            gst_amount,qst_amount,total_amount,labour_hours,hourly_rate,sent_at,expires_at)
                        VALUES (:id,:id,'SENT',60,40,100,5,9.98,114.98,1,40,'2026-01-03 09:00:00','2026-02-03 09:00:00')
                        """).bind("id", QUOTE_ID).then())).block(TIMEOUT);
    }

    @AfterEach
    void removeQuoteFixtures() {
        transactions.transactional(database.sql("DELETE FROM projects WHERE quote_id = :id").bind("id", QUOTE_ID).then()
                .then(database.sql("DELETE FROM quotes WHERE id = :id").bind("id", QUOTE_ID).then())
                .then(database.sql("DELETE FROM site_evaluations WHERE id = :id").bind("id", QUOTE_ID).then())
                .then(database.sql("DELETE FROM subcontractors WHERE id = :id").bind("id", QUOTE_ID).then())
                .then(database.sql("DELETE FROM quote_requests WHERE id = :id").bind("id", QUOTE_ID).then()))
                .block(TIMEOUT);
    }

    @Test
    void aRejectedProjectInsertReachesTheCallerAndLeavesNoProject() {
        database.sql("""
                ALTER TABLE projects ADD CONSTRAINT reject_test_installation CHECK (quote_id <> 573)
                """).then().block(TIMEOUT);
        try {
            StepVerifier.create(projects.createInstallationJob(QUOTE_REFERENCE, REQUEST_ID))
                    .expectErrorSatisfies(error -> assertThat(error)
                            .isInstanceOf(DataIntegrityViolationException.class)
                            .hasMessageContaining("reject_test_installation"))
                    .verify(TIMEOUT);

            assertThat(persistedProjectCount()).isZero();
            StepVerifier.create(ownerProjectCount()).expectNext(0L).expectComplete().verify(TIMEOUT);
        } finally {
            database.sql("ALTER TABLE projects DROP CONSTRAINT reject_test_installation").then().block(TIMEOUT);
        }
    }

    @Test
    void concurrentAndRepeatedAttemptsLeaveOneProjectForTheQuote() {
        Mono<Signal<Void>> attempt = projects.createInstallationJob(QUOTE_REFERENCE, REQUEST_ID)
                .subscribeOn(Schedulers.parallel())
                .materialize();

        StepVerifier.create(Flux.merge(attempt, attempt).collectList())
                .assertNext(results -> {
                    assertThat(results).extracting(Signal::getType)
                            .containsExactlyInAnyOrder(SignalType.ON_COMPLETE, SignalType.ON_ERROR);
                    assertThat(results).filteredOn(Signal::isOnError)
                            .singleElement().satisfies(result ->
                                    assertThat(result.getThrowable()).isInstanceOf(DuplicateKeyException.class));
                })
                .expectComplete().verify(TIMEOUT);
        StepVerifier.create(projects.createInstallationJob(QUOTE_REFERENCE, REQUEST_ID))
                .expectError(DuplicateKeyException.class).verify(TIMEOUT);

        assertThat(persistedProjectCount()).isEqualTo(1L);
        StepVerifier.create(ownerProjectCount()).expectNext(1L).expectComplete().verify(TIMEOUT);
    }

    @Test
    void aCallerFailureRollsBackItsCreatedProject() {
        var callerFailure = new IllegalStateException("Caller failed after Project creation");
        Mono<Void> caller = projects.createInstallationJob(QUOTE_REFERENCE, REQUEST_ID)
                .then(ownerProjectCount())
                .doOnNext(count -> assertThat(count).isEqualTo(1L))
                .then(Mono.error(callerFailure));

        StepVerifier.create(transactions.transactional(caller))
                .expectErrorSatisfies(error -> assertThat(error).isSameAs(callerFailure))
                .verify(TIMEOUT);

        assertThat(persistedProjectCount()).isZero();
        StepVerifier.create(ownerProjectCount()).expectNext(0L).expectComplete().verify(TIMEOUT);
    }

    private long persistedProjectCount() {
        return database.sql("SELECT COUNT(*) FROM projects WHERE quote_id = :id").bind("id", QUOTE_ID)
                .map(row -> row.get(0, Long.class)).one().block(TIMEOUT);
    }

    private Mono<Long> ownerProjectCount() {
        return projects.getProjectsAwaitingScheduling()
                .filter(project -> QUOTE_REFERENCE.equals(project.quoteReference()))
                .count();
    }
}
