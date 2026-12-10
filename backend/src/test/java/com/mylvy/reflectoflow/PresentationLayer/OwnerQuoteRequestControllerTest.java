package com.mylvy.reflectoflow.PresentationLayer;

import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.mockJwt;
import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.springSecurity;

import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequestRepository;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequestStatus;
import com.mylvy.reflectoflow.Security.Role;
import com.mylvy.reflectoflow.TestData;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.reactive.server.WebTestClient;

@SpringBootTest
@ActiveProfiles("test")
class OwnerQuoteRequestControllerTest {

    private static final String NEW_REQUESTS_URI = "/api/owner/quote-requests/new";

    @Autowired
    private ApplicationContext context;

    @Autowired
    private QuoteRequestRepository repository;

    private WebTestClient webTestClient;

    @BeforeEach
    void setUp() {
        webTestClient = WebTestClient.bindToApplicationContext(context)
                .apply(springSecurity())
                .configureClient()
                .build();
        repository.deleteAll().block();
    }

    private WebTestClient signedInAs(Role role) {
        return webTestClient.mutateWith(mockJwt().authorities(new SimpleGrantedAuthority("ROLE_" + role.name())));
    }

    @Test
    void owner_seesOnlySubmittedRequests_newestFirst() {
        repository.save(TestData.entity("oldest", QuoteRequestStatus.SUBMITTED, TestData.REQUESTED_AT)).block();
        repository.save(TestData.entity("newest", QuoteRequestStatus.SUBMITTED, TestData.REQUESTED_AT.plus(1, ChronoUnit.DAYS))).block();
        repository.save(TestData.entity("assigned", QuoteRequestStatus.UNDER_REVIEW, TestData.REQUESTED_AT.plus(2, ChronoUnit.DAYS))).block();

        signedInAs(Role.OWNER).get().uri(NEW_REQUESTS_URI).exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.length()").isEqualTo(2)
                .jsonPath("$[0].quoteRequestId").isEqualTo("newest")
                .jsonPath("$[0].name").isEqualTo("Marie Tremblay")
                .jsonPath("$[0].street").isEqualTo("123 Rue Principale")
                .jsonPath("$[0].city").isEqualTo("Chambly")
                .jsonPath("$[0].province").isEqualTo("QC")
                .jsonPath("$[0].postalCode").isEqualTo("J3L 1A1")
                .jsonPath("$[0].projectType").isEqualTo("RESIDENTIAL")
                .jsonPath("$[0].requestedAt").exists()
                .jsonPath("$[0].email").doesNotExist()
                .jsonPath("$[0].phone").doesNotExist()
                .jsonPath("$[1].quoteRequestId").isEqualTo("oldest");
    }

    @Test
    void owner_withNoSubmittedRequest_getsAnEmptyList() {
        repository.save(TestData.entity("assigned", QuoteRequestStatus.UNDER_REVIEW, TestData.REQUESTED_AT)).block();

        signedInAs(Role.OWNER).get().uri(NEW_REQUESTS_URI).exchange()
                .expectStatus().isOk()
                .expectBody().json("[]");
    }

    @Test
    void withoutAToken_returns401() {
        webTestClient.get().uri(NEW_REQUESTS_URI).exchange()
                .expectStatus().isUnauthorized();
    }

    @Test
    void client_returns403() {
        signedInAs(Role.CLIENT).get().uri(NEW_REQUESTS_URI).exchange()
                .expectStatus().isForbidden();
    }

    @Test
    void subcontractor_returns403() {
        signedInAs(Role.SUBCONTRACTOR).get().uri(NEW_REQUESTS_URI).exchange()
                .expectStatus().isForbidden();
    }

    @Test
    void owner_seesOneNewRequest() {
        repository.save(TestData.entity("request-1")).block();

        signedInAs(Role.OWNER).get().uri(NEW_REQUESTS_URI + "/request-1").exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.quoteRequestId").isEqualTo("request-1")
                .jsonPath("$.name").isEqualTo("Marie Tremblay")
                .jsonPath("$.email").doesNotExist();
    }

    @Test
    void aRequestThatIsNoLongerNew_isNotFound() {
        repository.save(TestData.entity("assigned", QuoteRequestStatus.EVALUATION_SCHEDULED, TestData.REQUESTED_AT)).block();

        signedInAs(Role.OWNER).get().uri(NEW_REQUESTS_URI + "/assigned").exchange()
                .expectStatus().isNotFound();
    }

    @Test
    void client_cannotSeeOneNewRequest() {
        repository.save(TestData.entity("request-1")).block();

        signedInAs(Role.CLIENT).get().uri(NEW_REQUESTS_URI + "/request-1").exchange()
                .expectStatus().isForbidden();
    }
}
