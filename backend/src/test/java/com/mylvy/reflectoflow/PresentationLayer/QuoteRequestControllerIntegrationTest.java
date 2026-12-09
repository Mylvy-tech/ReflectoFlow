package com.mylvy.reflectoflow.PresentationLayer;


import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequestRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.test.StepVerifier;
import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.springSecurity;

@SpringBootTest
@ActiveProfiles("test")
class QuoteRequestControllerIntegrationTest {

    @Autowired
    private ApplicationContext context;

    @Autowired
    private QuoteRequestRepository repository;

    private WebTestClient webTestClient;

    @BeforeEach
    void setUp() {
        webTestClient = WebTestClient
                .bindToApplicationContext(context)
                .apply(springSecurity())
                .build();

        repository.deleteAll().block();
    }

    private static String body(String email, String phone, String postalCode, String windowCount) {
        return """
                {
                  "name": "Marie Tremblay",
                  "email": "%s",
                  "phone": "%s",
                  "street": "123 Rue Principale",
                  "city": "Chambly",
                  "province": "QC",
                  "postalCode": "%s",
                  "projectType": "RESIDENTIAL",
                  "requestedWindowCount": %s
                }
                """.formatted(email, phone, postalCode, windowCount);
    }

    private static final String VALID_BODY = body("marie@example.com", "5145551234", "J3L 1A1", "6");

    private WebTestClient.ResponseSpec post(String json, String acceptLanguage) {
        WebTestClient.RequestBodySpec request = webTestClient.post()
                .uri("/api/quote-requests")
                .contentType(MediaType.APPLICATION_JSON);
        if (acceptLanguage != null) {
            request.header("Accept-Language", acceptLanguage);
        }
        return request.bodyValue(json).exchange();
    }

    private void assertNothingSaved() {
        StepVerifier.create(repository.count()).expectNext(0L).verifyComplete();
    }

    @Test
    void validRequest_returns201_andIsSavedAsSubmitted() {
        post(VALID_BODY, null)
                .expectStatus().isCreated()
                .expectBody()
                .jsonPath("$.status").isEqualTo("SUBMITTED")
                .jsonPath("$.quoteRequestId").isNotEmpty()
                .jsonPath("$.name").isEqualTo("Marie Tremblay");

        StepVerifier.create(repository.count()).expectNext(1L).verifyComplete();
    }

    @Test
    void emptyBody_returns400_listsEveryRequiredField_andSavesNothing() {
        post("{}", null)
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.errors.length()").isEqualTo(9);

        assertNothingSaved();
    }

    @Test
    void listingTheRequests_isNotPublic() {
        webTestClient.get().uri("/api/quote-requests").exchange()
                .expectStatus().isUnauthorized();
    }

    @Test
    void wrongFormats_return400_withOneMessagePerWrongField() {
        post(body("not-an-email", "12345", "12345", "0"), null)
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.errors.length()").isEqualTo(4);

        assertNothingSaved();
    }

    @Test
    void messages_followTheAcceptLanguageHeader() {
        post("{}", "en")
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.errors[?(@.field == 'name')].message").isEqualTo("Name is required.");

        post("{}", "fr")
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.errors[?(@.field == 'name')].message").isEqualTo("Le nom est obligatoire.");
    }

    @Test
    void unknownProjectType_returns400_andSavesNothing() {
        post(VALID_BODY.replace("RESIDENTIAL", "HOUSE"), null)
                .expectStatus().isBadRequest();

        assertNothingSaved();
    }

    @Test
    void textInsteadOfNumber_returns400_andSavesNothing() {
        post(body("marie@example.com", "5145551234", "J3L 1A1", "\"six\""), null)
                .expectStatus().isBadRequest();

        assertNothingSaved();
    }

    @Test
    void missingBody_returns400() {
        webTestClient.post()
                .uri("/api/quote-requests")
                .contentType(MediaType.APPLICATION_JSON)
                .exchange()
                .expectStatus().isBadRequest();
    }
}
