package com.mylvy.reflectoflow.BusinessLayer.Geopify;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpMethod;
import org.springframework.web.reactive.function.client.*;
import org.springframework.web.util.UriComponentsBuilder;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.time.Duration;
import java.util.concurrent.TimeoutException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GeoapifyClientTest {

    @Mock
    private ExchangeFunction exchangeFunction;

    private GeoapifyClient geoapifyClient;

    @BeforeEach
    void setUp() {
        WebClient webClient = WebClient.builder()
                .baseUrl("https://api.geoapify.com")
                .exchangeFunction(exchangeFunction)
                .build();

        geoapifyClient = new GeoapifyClient(
                webClient, "test-api-key"
        );
    }

    private void mockSuccessfulResponse(String body) {
        ClientResponse response = ClientResponse
                .create(HttpStatus.OK)
                .header("Content-Type", "application/json")
                .body(body)
                .build();

        when(exchangeFunction.exchange(any(ClientRequest.class)))
                .thenReturn(Mono.just(response));
    }

    private String getQueryParameter(String name) {
        ArgumentCaptor<ClientRequest> captor =
                ArgumentCaptor.forClass(ClientRequest.class);

        verify(exchangeFunction).exchange(captor.capture());

        return UriComponentsBuilder
                .fromUri(captor.getValue().url())
                .build()
                .getQueryParams()
                .getFirst(name);
    }

    @Test
    void autocomplete_validAddress_returnsResponse() {
        mockSuccessfulResponse("""
                {
                    "results": [
                        {
                            "housenumber": "255",
                            "street": "Rue Quesnel",
                            "city": "Montréal",
                            "state_code": "QC",
                            "postcode": "H3J 1G5"
                        }
                    ]
                }
                """);

        StepVerifier.create(
                        geoapifyClient.autocomplete("255 ques", "fr"))
                .assertNext(response -> {
                    assertEquals(1, response.results().size());

                    assertEquals("255",
                            response.results().getFirst().houseNumber());

                    assertEquals("Rue Quesnel",
                            response.results().getFirst().street());
                })
                .verifyComplete();
    }

    @Test
    void autocomplete_frenchLanguage_sendsFrenchParameter() {
        mockSuccessfulResponse("{\"results\": []}");

        StepVerifier.create(
                        geoapifyClient.autocomplete("255 ques", "fr"))
                .expectNextCount(1)
                .verifyComplete();

        assertEquals("fr", getQueryParameter("lang"));
    }

    @Test
    void autocomplete_englishLanguage_sendsEnglishParameter() {
        mockSuccessfulResponse("{\"results\": []}");

        StepVerifier.create(
                        geoapifyClient.autocomplete("255 ques", "en"))
                .expectNextCount(1)
                .verifyComplete();

        assertEquals("en", getQueryParameter("lang"));
    }

    @Test
    void autocomplete_sendsCorrectRequest() {
        mockSuccessfulResponse("{\"results\": []}");

        StepVerifier.create(
                        geoapifyClient.autocomplete("255 ques", "fr"))
                .expectNextCount(1)
                .verifyComplete();

        ArgumentCaptor<ClientRequest> captor =
                ArgumentCaptor.forClass(ClientRequest.class);

        verify(exchangeFunction).exchange(captor.capture());

        ClientRequest request = captor.getValue();

        assertEquals(HttpMethod.GET, request.method());

        assertEquals("/v1/geocode/autocomplete",
                request.url().getPath());

        var params = UriComponentsBuilder
                .fromUri(request.url())
                .build()
                .getQueryParams();

        assertEquals("test-api-key", params.getFirst("apiKey"));
        assertEquals("json", params.getFirst("format"));
        assertEquals("countrycode:ca", params.getFirst("filter"));
        assertEquals("20", params.getFirst("limit"));
        assertEquals("fr", params.getFirst("lang"));
    }

    @Test
    void autocomplete_numericInput_appendsLocation() {
        mockSuccessfulResponse("{\"results\": []}");

        StepVerifier.create(
                        geoapifyClient.autocomplete("255", "fr"))
                .expectNextCount(1)
                .verifyComplete();

        assertEquals(
                "255 Montréal Québec Canada",
                org.springframework.web.util.UriUtils.decode(
                        getQueryParameter("text"),
                        java.nio.charset.StandardCharsets.UTF_8
                )
        );
    }

    @Test
    void autocomplete_emptyResponse_returnsEmptyResults() {
        mockSuccessfulResponse("{\"results\": []}");

        StepVerifier.create(
                        geoapifyClient.autocomplete("255 ques", "fr"))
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
                        geoapifyClient.autocomplete("255 ques", "fr"))
                .expectError(WebClientResponseException.class)
                .verify();
    }

    @Test
    void autocomplete_timeout_returnsTimeoutException() {
        when(exchangeFunction.exchange(any(ClientRequest.class)))
                .thenReturn(Mono.never());

        StepVerifier.withVirtualTime(() ->
                        geoapifyClient.autocomplete("255 ques", "fr"))
                .expectSubscription()
                .thenAwait(Duration.ofSeconds(5))
                .expectError(TimeoutException.class)
                .verify();
    }
}