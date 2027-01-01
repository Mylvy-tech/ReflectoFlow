package com.mylvy.reflectoflow.DataLayer.subcontractorAvailability;

import com.mylvy.reflectoflow.DataLayer.Subcontractor.InvitationStatus;
import com.mylvy.reflectoflow.DataLayer.Subcontractor.Subcontractor;
import com.mylvy.reflectoflow.DataLayer.Subcontractor.SubcontractorRepository;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;
import reactor.test.StepVerifier;

@SpringBootTest(properties = "spring.r2dbc.url=r2dbc:h2:mem:///subcontractor_availability_repository_test;"
        + "DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE")
@ActiveProfiles("test")
class SubcontractorAvailabilityRepositoryIntegrationTest {

    private static final Instant EIGHT = Instant.parse("2027-01-15T13:00:00Z");
    private static final Instant NOON = Instant.parse("2027-01-15T17:00:00Z");

    @Autowired
    private SubcontractorAvailabilityRepository availabilities;

    @Autowired
    private SubcontractorRepository subcontractors;

    private int subcontractorId;

    @BeforeEach
    void setUp() {
        availabilities.deleteAll().block();
        subcontractors.deleteAll().block();
        subcontractorId = subcontractors.save(new Subcontractor(null, "Camille Martin", "camille@example.com",
                "5145550100", true, null, InvitationStatus.SENT, "inv_camille")).block().id();
    }

    @Test
    void anAvailabilityThatEndsBeforeItStarts_isRefused() {
        StepVerifier.create(availabilities.save(new SubcontractorAvailability(null, subcontractorId, NOON, EIGHT)))
                .expectError(DataIntegrityViolationException.class)
                .verify();
    }
}
