package com.mylvy.reflectoflow.DataLayer.quoteRequest;


import static org.assertj.core.api.Assertions.assertThat;

import com.mylvy.reflectoflow.TestData;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataAccessException;
import org.springframework.test.context.ActiveProfiles;
import reactor.test.StepVerifier;

@SpringBootTest
@ActiveProfiles("test")
class QuoteRequestRepositoryIntegrationTest {

    @Autowired
    private QuoteRequestRepository repository;

    @BeforeEach
    void cleanTable() {
        repository.deleteAll().block();
    }

    @Test
    void save_generatesTheId_andStoresEveryField() {
        QuoteRequest entity = TestData.entity("public-1");
        entity.setMainObjective(QuoteRequestObjective.PRIVACY);
        entity.setDesiredFilm("Frosted");
        entity.setPrivacyImportance(4);
        entity.setProjectDescription("Street-facing windows");

        StepVerifier.create(repository.save(entity).flatMap(saved -> repository.findById(saved.getId())))
                .assertNext(found -> {
                    assertThat(found.getId()).isNotNull();
                    assertThat(found.getQuoteRequestIdentifier().getQuoteRequestId()).isEqualTo("public-1");
                    assertThat(found.getName()).isEqualTo("Marie Tremblay");
                    assertThat(found.getEmail()).isEqualTo("marie@example.com");
                    assertThat(found.getPhone()).isEqualTo("5145551234");
                    assertThat(found.getServiceAddress().getStreet()).isEqualTo("123 Rue Principale");
                    assertThat(found.getServiceAddress().getCity()).isEqualTo("Chambly");
                    assertThat(found.getServiceAddress().getProvince()).isEqualTo("QC");
                    assertThat(found.getServiceAddress().getPostalCode()).isEqualTo("J3L 1A1");
                    assertThat(found.getRequestedWindowCount()).isEqualTo(6);
                    assertThat(found.getMainObjective()).isEqualTo(QuoteRequestObjective.PRIVACY);
                    assertThat(found.getDesiredFilm()).isEqualTo("Frosted");
                    assertThat(found.getPrivacyImportance()).isEqualTo(4);
                    assertThat(found.getProjectDescription()).isEqualTo("Street-facing windows");
                    assertThat(found.getStatus()).isEqualTo(QuoteRequestStatus.SUBMITTED);
                    assertThat(found.getRequestedAt()).isEqualTo(TestData.REQUESTED_AT);
                })
                .verifyComplete();
    }

    @Test
    void findByPublicId_returnsTheMatchingRequest_orNothing() {
        repository.save(TestData.entity("public-1")).block();

        StepVerifier.create(repository.findByQuoteRequestIdentifier_QuoteRequestId("public-1"))
                .assertNext(found -> assertThat(found.getName()).isEqualTo("Marie Tremblay"))
                .verifyComplete();
        StepVerifier.create(repository.findByQuoteRequestIdentifier_QuoteRequestId("does-not-exist"))
                .verifyComplete();
    }

    @Test
    void findAllByStatusOrderByRequestedAtDesc_keepsOnlyThatStatus_newestFirst() {
        repository.save(TestData.entity("oldest", QuoteRequestStatus.SUBMITTED, TestData.REQUESTED_AT)).block();
        repository.save(TestData.entity("newest", QuoteRequestStatus.SUBMITTED, TestData.REQUESTED_AT.plus(2, ChronoUnit.DAYS))).block();
        repository.save(TestData.entity("middle", QuoteRequestStatus.SUBMITTED, TestData.REQUESTED_AT.plus(1, ChronoUnit.DAYS))).block();
        repository.save(TestData.entity("assigned", QuoteRequestStatus.UNDER_REVIEW, TestData.REQUESTED_AT.plus(3, ChronoUnit.DAYS))).block();

        StepVerifier.create(repository.findAllByStatusOrderByRequestedAtDesc(QuoteRequestStatus.SUBMITTED)
                        .map(found -> found.getQuoteRequestIdentifier().getQuoteRequestId()))
                .expectNext("newest", "middle", "oldest")
                .verifyComplete();
    }

    @Test
    void findAllByStatusOrderByRequestedAtDesc_withNoMatch_returnsNothing() {
        repository.save(TestData.entity("assigned", QuoteRequestStatus.UNDER_REVIEW, TestData.REQUESTED_AT)).block();

        StepVerifier.create(repository.findAllByStatusOrderByRequestedAtDesc(QuoteRequestStatus.SUBMITTED))
                .verifyComplete();
    }

    @Test
    void save_withMissingRequiredFields_isRejected() {
        StepVerifier.create(repository.save(new QuoteRequest()))
                .expectError(DataAccessException.class)
                .verify();
    }

    @Test
    void save_withADuplicatePublicId_isRejected() {
        repository.save(TestData.entity("public-1")).block();

        StepVerifier.create(repository.save(TestData.entity("public-1")))
                .expectError(DataAccessException.class)
                .verify();
    }
}
