package com.mylvy.reflectoflow.PresentationLayer;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.mylvy.reflectoflow.BusinessLayer.TrackingLinkService;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequest;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequestRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

// Review of PR #8: the request and its tracking link are saved in ONE transaction.
// The real API and the real H2 database; only the tracking link service is a mock, so the test
// can make "saving the link" fail after the request row was written.
@SpringBootTest
@ActiveProfiles("test")
class QuoteRequestTransactionTest {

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

    @MockitoBean
    private TrackingLinkService trackingLinkService;

    private WebTestClient webTestClient;

    @BeforeEach
    void setUp() {
        webTestClient = WebTestClient.bindToApplicationContext(context).build();
        quoteRequestRepository.deleteAll().block();
    }

    // Fails if the request stays in the database when its link cannot be saved: the Visitor would see
    // an error, send the form again, and the company would get the same request twice.
    @Test
    void whenTheLinkCannotBeSaved_theRequestIsCancelledToo_andNoEmailIsSent() {
        when(trackingLinkService.createLink(any(QuoteRequest.class)))
                .thenReturn(Mono.error(new RuntimeException("database down")));

        webTestClient.post()
                .uri("/api/quote-requests")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(VALID_BODY)
                .exchange()
                .expectStatus().is5xxServerError();

        StepVerifier.create(quoteRequestRepository.count()).expectNext(0L).verifyComplete();
        verify(trackingLinkService, never()).sendLink(any(), any());
    }
}
