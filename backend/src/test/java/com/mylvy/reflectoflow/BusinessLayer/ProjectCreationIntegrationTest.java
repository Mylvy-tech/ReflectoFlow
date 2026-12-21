package com.mylvy.reflectoflow.BusinessLayer;

import com.mylvy.reflectoflow.ProjectTestFixtures;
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
        transactions.transactional(ProjectTestFixtures.seedQuote(database, QUOTE_ID, REQUEST_ID, "Sophie Amelin"))
                .block(TIMEOUT);
    }

    @AfterEach
    void removeQuoteFixtures() {
        transactions.transactional(ProjectTestFixtures.removeQuote(database, QUOTE_ID)).block(TIMEOUT);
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
