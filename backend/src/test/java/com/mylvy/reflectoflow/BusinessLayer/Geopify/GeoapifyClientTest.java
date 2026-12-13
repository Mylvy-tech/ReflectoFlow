package com.mylvy.reflectoflow.BusinessLayer.Geopify;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.client.ClientRequest;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.ExchangeFunction;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import org.springframework.web.util.UriComponentsBuilder;
import org.springframework.web.util.UriUtils;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Objects;
import java.util.concurrent.TimeoutException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class GeoapifyClientTest {

    private ExchangeFunction exchangeFunction;
    private GeoapifyClient geoapifyClient;

    @BeforeEach
    void setUp() {
        exchangeFunction = mock(ExchangeFunction.class);

        WebClient webClient = WebClient.builder()
                .baseUrl("https://api.geoapify.com")
                .exchangeFunction(exchangeFunction)
                .build();

        geoapifyClient = new GeoapifyClient(
                webClient,
                "test-api-key"
        );
    }

    private void mockSuccessfulResponse(String body) {
        ClientResponse response = ClientResponse
                .create(HttpStatus.OK)
                .header(
                        HttpHeaders.CONTENT_TYPE,
                        MediaType.APPLICATION_JSON_VALUE
                )
                .body(body)
                .build();

        when(exchangeFunction.exchange(any(ClientRequest.class)))
                .thenReturn(Mono.just(response));
    }

    private void mockEmptyResponse() {
        mockSuccessfulResponse("""
                {"results":[]}
                """);
    }

    private ClientRequest captureRequest() {
        ArgumentCaptor<ClientRequest> captor =
                ArgumentCaptor.forClass(ClientRequest.class);

        verify(exchangeFunction).exchange(captor.capture());

        return captor.getValue();
    }

    private String getQueryParam(
            ClientRequest request, String name) {

        String value = Objects.requireNonNull(
                UriComponentsBuilder
                        .fromUri(request.url())
                        .build(true)
                        .getQueryParams()
                        .getFirst(name),
                "Missing query parameter: " + name
        );

        return UriUtils.decode(
                value,
                StandardCharsets.UTF_8
        );
    }

    @Test
    void autocomplete_sendsCorrectRequest() {
        mockEmptyResponse();

        StepVerifier.create(
                        geoapifyClient.autocomplete("255 Décarie", "fr"))
                .expectNextCount(1)
                .verifyComplete();

        ClientRequest request = captureRequest();

        assertEquals(HttpMethod.GET, request.method());

        assertEquals(
                "api.geoapify.com",
                request.url().getHost()
        );

        assertEquals(
                "/v1/geocode/autocomplete",
                request.url().getPath()
        );

        assertEquals(
                "255 Décarie",
                getQueryParam(request, "text")
        );

        assertEquals(
                "test-api-key",
                getQueryParam(request, "apiKey")
        );

        assertEquals(
                "json",
                getQueryParam(request, "format")
        );

        assertEquals(
                "countrycode:ca|circle:-73.5673,45.5017,80000",
                getQueryParam(request, "filter")
        );

        assertEquals(
                "proximity:-73.5673,45.5017",
                getQueryParam(request, "bias")
        );

        assertEquals(
                "20",
                getQueryParam(request, "limit")
        );

        assertEquals(
                "fr",
                getQueryParam(request, "lang")
        );
    }

    @Test
    void autocomplete_numericInput_appendsLocation() {
        mockEmptyResponse();

        StepVerifier.create(
                        geoapifyClient.autocomplete("255", "fr"))
                .expectNextCount(1)
                .verifyComplete();

        assertEquals(
                "255 Québec Canada",
                getQueryParam(captureRequest(), "text")
        );
    }

    @Test
    void autocomplete_numericInputWithComma_appendsLocation() {
        mockEmptyResponse();

        StepVerifier.create(
                        geoapifyClient.autocomplete("255,", "fr"))
                .expectNextCount(1)
                .verifyComplete();

        assertEquals(
                "255 Québec Canada",
                getQueryParam(captureRequest(), "text")
        );
    }

    @Test
    void autocomplete_oneLetterStreetPrefix_appendsLocation() {
        mockEmptyResponse();

        StepVerifier.create(
                        geoapifyClient.autocomplete("255, r", "fr"))
                .expectNextCount(1)
                .verifyComplete();

        assertEquals(
                "255 r Québec Canada",
                getQueryParam(captureRequest(), "text")
        );
    }

    @Test
    void autocomplete_twoLetterStreetPrefix_appendsLocation() {
        mockEmptyResponse();

        StepVerifier.create(
                        geoapifyClient.autocomplete("255, ru", "fr"))
                .expectNextCount(1)
                .verifyComplete();

        assertEquals(
                "255 ru Québec Canada",
                getQueryParam(captureRequest(), "text")
        );
    }

    @Test
    void autocomplete_threeLetterStreetPrefix_doesNotAppendLocation() {
        mockEmptyResponse();

        StepVerifier.create(
                        geoapifyClient.autocomplete("255 rue", "fr"))
                .expectNextCount(1)
                .verifyComplete();

        assertEquals(
                "255 rue",
                getQueryParam(captureRequest(), "text")
        );
    }

    @Test
    void autocomplete_normalizesCommas() {
        mockEmptyResponse();

        StepVerifier.create(
                        geoapifyClient.autocomplete(
                                "255, Boulevard Décarie", "fr"))
                .expectNextCount(1)
                .verifyComplete();

        assertEquals(
                "255 Boulevard Décarie",
                getQueryParam(captureRequest(), "text")
        );
    }

    @Test
    void autocomplete_normalizesWhitespace() {
        mockEmptyResponse();

        StepVerifier.create(
                        geoapifyClient.autocomplete(
                                "  255   Boulevard   Décarie  ", "fr"))
                .expectNextCount(1)
                .verifyComplete();

        assertEquals(
                "255 Boulevard Décarie",
                getQueryParam(captureRequest(), "text")
        );
    }

    @Test
    void autocomplete_fullAddress_doesNotAppendLocation() {
        mockEmptyResponse();

        StepVerifier.create(
                        geoapifyClient.autocomplete(
                                "255 Rue Saint-Charles Longueuil", "fr"))
                .expectNextCount(1)
                .verifyComplete();

        assertEquals(
                "255 Rue Saint-Charles Longueuil",
                getQueryParam(captureRequest(), "text")
        );
    }

    @Test
    void autocomplete_frenchLanguage_sendsFrenchParameter() {
        mockEmptyResponse();

        StepVerifier.create(
                        geoapifyClient.autocomplete("255 Décarie", "fr"))
                .expectNextCount(1)
                .verifyComplete();

        assertEquals(
                "fr",
                getQueryParam(captureRequest(), "lang")
        );
    }

    @Test
    void autocomplete_englishLanguage_sendsEnglishParameter() {
        mockEmptyResponse();

        StepVerifier.create(
                        geoapifyClient.autocomplete("255 Decarie", "en"))
                .expectNextCount(1)
                .verifyComplete();

        assertEquals(
                "en",
                getQueryParam(captureRequest(), "lang")
        );
    }

    @Test
    void autocomplete_validAddress_returnsResponse() {
        mockSuccessfulResponse("""
                {
                    "results": [
                        {
                            "housenumber": "255",
                            "street": "Rue Quesnel",
                            "address_line1": "255 Rue Quesnel",
                            "city": "Montréal",
                            "state": "Québec",
                            "state_code": "QC",
                            "postcode": "H3J 1G5",
                            "formatted": "255 Rue Quesnel, Montréal",
                            "result_type": "building"
                        }
                    ]
                }
                """);

        StepVerifier.create(
                        geoapifyClient.autocomplete("255 ques", "fr"))
                .assertNext(response -> {
                    assertNotNull(response);
                    assertEquals(1, response.results().size());

                    var address = response.results().getFirst();

                    assertEquals("255", address.houseNumber());
                    assertEquals("Rue Quesnel", address.street());
                    assertEquals("255 Rue Quesnel", address.addressLine());
                    assertEquals("Montréal", address.city());
                    assertEquals("Québec", address.state());
                    assertEquals("QC", address.stateCode());
                    assertEquals("H3J 1G5", address.postalCode());
                    assertEquals(
                            "255 Rue Quesnel, Montréal",
                            address.formatted()
                    );
                    assertEquals("building", address.resultType());
                })
                .verifyComplete();
    }

    @Test
    void autocomplete_emptyResponse_returnsEmptyResults() {
        mockEmptyResponse();

        StepVerifier.create(
                        geoapifyClient.autocomplete("unknown address", "fr"))
                .assertNext(response ->
                        assertTrue(response.results().isEmpty()))
                .verifyComplete();
    }

    @Test
    void autocomplete_apiFailure_returnsError() {
        ClientResponse response = ClientResponse
                .create(HttpStatus.SERVICE_UNAVAILABLE)
                .build();

        when(exchangeFunction.exchange(any(ClientRequest.class)))
                .thenReturn(Mono.just(response));

        StepVerifier.create(
                        geoapifyClient.autocomplete("255 Décarie", "fr"))
                .expectError(WebClientResponseException.class)
                .verify();
    }

    @Test
    void autocomplete_timeout_returnsTimeoutException() {
        when(exchangeFunction.exchange(any(ClientRequest.class)))
                .thenReturn(Mono.never());

        StepVerifier.withVirtualTime(() ->
                        geoapifyClient.autocomplete("255 Décarie", "fr"))
                .expectSubscription()
                .thenAwait(Duration.ofSeconds(5))
                .expectError(TimeoutException.class)
                .verify();
    }
}
