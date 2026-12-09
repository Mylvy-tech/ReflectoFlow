package com.mylvy.reflectoflow.DataLayer.trackingLink;

import static org.assertj.core.api.Assertions.assertThat;

import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequestRepository;
import com.mylvy.reflectoflow.TestData;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessException;
import org.springframework.test.context.ActiveProfiles;
import reactor.test.StepVerifier;

// Runs the V2 migration on H2: these tests also check the new table.
@SpringBootTest
@ActiveProfiles("test")
class TrackingLinkRepositoryTest {

    private static final Instant LATER = Instant.parse("2030-01-01T00:00:00Z");

    @Autowired
    private TrackingLinkRepository trackingLinkRepository;

    @Autowired
    private QuoteRequestRepository quoteRequestRepository;

    @BeforeEach
    void cleanTables() {
        // Deleting the requests also deletes their links (ON DELETE CASCADE)
        quoteRequestRepository.deleteAll().block();
        quoteRequestRepository.save(TestData.entity("public-1")).block();
    }

    private TrackingLink link(String quoteRequestId, String hash) {
        return new TrackingLink(null, quoteRequestId, hash, LATER, Instant.now());
    }

    // Fails if a link cannot be found by its hash (then no tracking link would ever work)
    @Test
    void findByTokenHash_returnsTheMatchingLink_orNothing() {
        trackingLinkRepository.save(link("public-1", "hash-1")).block();

        StepVerifier.create(trackingLinkRepository.findByTokenHash("hash-1"))
                .assertNext(found -> assertThat(found.getQuoteRequestId()).isEqualTo("public-1"))
                .verifyComplete();
        StepVerifier.create(trackingLinkRepository.findByTokenHash("hash-2")).verifyComplete();
    }

    // Fails if two links could share a hash (one token would open two requests)
    @Test
    void save_withADuplicateHash_isRejected() {
        trackingLinkRepository.save(link("public-1", "hash-1")).block();

        StepVerifier.create(trackingLinkRepository.save(link("public-1", "hash-1")))
                .expectError(DataAccessException.class)
                .verify();
    }

    // Fails if a link could point to a request that does not exist
    @Test
    void save_forAnUnknownRequest_isRejected() {
        StepVerifier.create(trackingLinkRepository.save(link("does-not-exist", "hash-1")))
                .expectError(DataAccessException.class)
                .verify();
    }

    // Fails if links stay behind after their request is deleted
    @Test
    void deletingTheRequest_deletesItsLinks() {
        trackingLinkRepository.save(link("public-1", "hash-1")).block();

        quoteRequestRepository.deleteAll().block();

        StepVerifier.create(trackingLinkRepository.count()).expectNext(0L).verifyComplete();
    }
}
