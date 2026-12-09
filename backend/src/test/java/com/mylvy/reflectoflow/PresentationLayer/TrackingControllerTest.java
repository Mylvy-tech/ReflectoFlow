package com.mylvy.reflectoflow.PresentationLayer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequestRepository;
import com.mylvy.reflectoflow.DataLayer.trackingLink.TrackingLink;
import com.mylvy.reflectoflow.DataLayer.trackingLink.TrackingLinkRepository;
import com.mylvy.reflectoflow.Email.EmailMessage;
import com.mylvy.reflectoflow.Email.EmailSender;
import com.mylvy.reflectoflow.PresentationLayer.QuoteRequest.QuoteRequResponseModel;
import com.mylvy.reflectoflow.TestData;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

// The whole back end of US-27 with the real API and the H2 database. Only the email sender is a mock.
@SpringBootTest
@ActiveProfiles("test")
class TrackingControllerTest {

    private static final Pattern TRACKING_LINK = Pattern.compile("/track/([A-Za-z0-9_-]{43})");

    private static final String VALID_BODY = """
            {
              "name": "Marie Tremblay",
              "email": "marie@example.com",
              "phone": "5145551234",
              "street": "123 Rue Principale",
              "city": "Chambly",
              "province": "QC",
              "postalCode": "J3L 1A1",
              "projectType": "RESIDENTIAL",
              "requestedWindowCount": 6
            }
            """;

    @Autowired
    private ApplicationContext context;

    @Autowired
    private QuoteRequestRepository quoteRequestRepository;

    @Autowired
    private TrackingLinkRepository trackingLinkRepository;

    @MockitoBean
    private EmailSender emailSender;

    private WebTestClient webTestClient;

    @BeforeEach
    void setUp() {
        webTestClient = WebTestClient.bindToApplicationContext(context).build();
        quoteRequestRepository.deleteAll().block();   // also deletes the links (ON DELETE CASCADE)
        when(emailSender.send(any(EmailMessage.class))).thenReturn(Mono.empty());
    }

    // Written here on purpose, without the app's TrackingTokenService: the test checks the app
    // against SHA-256 itself, not against its own code.
    private static String sha256Hex(String text) throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
        return HexFormat.of().formatHex(digest);
    }

    private QuoteRequResponseModel submit(String acceptLanguage) {
        WebTestClient.RequestBodySpec request = webTestClient.post()
                .uri("/api/quote-requests")
                .contentType(MediaType.APPLICATION_JSON);
        if (acceptLanguage != null) {
            request.header("Accept-Language", acceptLanguage);
        }
        return request.bodyValue(VALID_BODY).exchange()
                .expectStatus().isCreated()
                .expectBody(QuoteRequResponseModel.class)
                .returnResult()
                .getResponseBody();
    }

    private EmailMessage theOnlyEmailSent() {
        ArgumentCaptor<EmailMessage> captor = ArgumentCaptor.forClass(EmailMessage.class);
        verify(emailSender).send(captor.capture());   // verify = exactly once
        return captor.getValue();
    }

    private static String tokenIn(EmailMessage email) {
        Matcher matcher = TRACKING_LINK.matcher(email.text());
        assertThat(matcher.find()).as("the email contains a tracking link").isTrue();
        return matcher.group(1);
    }

    private void saveLink(String quoteRequestId, String token, Instant expiresAt) throws Exception {
        trackingLinkRepository.save(new TrackingLink(null, quoteRequestId, sha256Hex(token), expiresAt, Instant.now()))
                .block();
    }

    // The main scenario (AC 1, 2, 5), from the submitted form to the tracking page data
    @Test
    void submitting_createsOneLink_whoseTokenOpensTheRequest_andOnlyTheHashIsStored() throws Exception {
        String requestId = submit("en").getQuoteRequestId();

        // AC 1: one email, to the Visitor, in the language of the form, with a link holding a token
        EmailMessage email = theOnlyEmailSent();
        assertThat(email.to()).isEqualTo("marie@example.com");
        assertThat(email.subject()).isEqualTo("Follow your quote request - Reflecto Prestige");
        String token = tokenIn(email);

        // AC 5: exactly one link for this request, holding the SHA-256 hash of the token, not the token
        List<TrackingLink> links = trackingLinkRepository.findByQuoteRequestId(requestId).collectList().block();
        assertThat(links).hasSize(1);
        assertThat(links.get(0).getTokenHash()).isEqualTo(sha256Hex(token)).isNotEqualTo(token);

        // AC 2: the token opens this request, with no personal data in the answer
        webTestClient.get().uri("/api/tracking/{token}", token).exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.quoteRequestId").isEqualTo(requestId)
                .jsonPath("$.status").isEqualTo("SUBMITTED")
                .jsonPath("$.projectType").isEqualTo("RESIDENTIAL")
                .jsonPath("$.requestedAt").isNotEmpty()
                .jsonPath("$.name").doesNotExist()
                .jsonPath("$.email").doesNotExist()
                .jsonPath("$.phone").doesNotExist()
                .jsonPath("$.street").doesNotExist();
    }

    // AC 2: never another Client's data. Fails if a token could open a request that is not its own.
    @Test
    void eachToken_opensOnlyItsOwnRequest() throws Exception {
        quoteRequestRepository.save(TestData.entity("request-a")).block();
        quoteRequestRepository.save(TestData.entity("request-b")).block();
        Instant tomorrow = Instant.now().plus(Duration.ofDays(1));
        saveLink("request-a", "token-of-a", tomorrow);
        saveLink("request-b", "token-of-b", tomorrow);

        webTestClient.get().uri("/api/tracking/{token}", "token-of-a").exchange()
                .expectStatus().isOk()
                .expectBody().jsonPath("$.quoteRequestId").isEqualTo("request-a");
        webTestClient.get().uri("/api/tracking/{token}", "token-of-b").exchange()
                .expectStatus().isOk()
                .expectBody().jsonPath("$.quoteRequestId").isEqualTo("request-b");
    }

    // AC 3: fails if an expired link still shows the request, or looks like an unknown one
    @Test
    void expiredToken_returns410_withoutTheRequest() throws Exception {
        quoteRequestRepository.save(TestData.entity("request-a")).block();
        saveLink("request-a", "old-token", Instant.now().minusSeconds(60));

        webTestClient.get().uri("/api/tracking/{token}", "old-token").exchange()
                .expectStatus().isEqualTo(410)
                .expectBody().jsonPath("$.quoteRequestId").doesNotExist();
    }

    // AC 4: fails if an unknown token gives anything else than 404
    @Test
    void unknownToken_returns404() {
        webTestClient.get().uri("/api/tracking/{token}", "this-token-does-not-exist").exchange()
                .expectStatus().isNotFound();
    }

    // DoD: a failed email is logged and does not cancel the action
    @Test
    void failedEmail_stillReturns201_andKeepsTheRequest() {
        when(emailSender.send(any(EmailMessage.class))).thenReturn(Mono.error(new RuntimeException("Resend is down")));

        submit("fr");

        StepVerifier.create(quoteRequestRepository.count()).expectNext(1L).verifyComplete();
    }

    // The language is saved with the request for later emails. Fails if Accept-Language is ignored,
    // or if a missing header does not give French.
    @Test
    void theLanguageOfTheForm_isSavedWithTheRequest() {
        String english = submit("en-CA").getQuoteRequestId();
        String noHeader = submit(null).getQuoteRequestId();

        StepVerifier.create(quoteRequestRepository.findByQuoteRequestIdentifier_QuoteRequestId(english))
                .assertNext(saved -> assertThat(saved.getLanguage()).isEqualTo("en"))
                .verifyComplete();
        StepVerifier.create(quoteRequestRepository.findByQuoteRequestIdentifier_QuoteRequestId(noHeader))
                .assertNext(saved -> assertThat(saved.getLanguage()).isEqualTo("fr"))
                .verifyComplete();
    }
}
