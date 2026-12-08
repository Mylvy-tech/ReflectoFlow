package com.mylvy.reflectoflow.configuration;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.reactive.server.WebTestClient;

@SpringBootTest
@ActiveProfiles("test")
class CorsConfigTest {

    private static final String NEW_REQUESTS_URI = "/api/owner/quote-requests/new";
    private static final String OTHER_ORIGIN = "https://other-site.example";

    private static final String API_BASE_URL = "http://localhost:8080";

    @Autowired
    private ApplicationContext context;

    @Value("${app.cors.allowed-origin}")
    private String allowedOrigin;

    private WebTestClient webTestClient;

    @BeforeEach
    void setUp() {
        webTestClient = WebTestClient.bindToApplicationContext(context)
                .configureClient()
                .baseUrl(API_BASE_URL)
                .build();
    }

    private WebTestClient.ResponseSpec preflightFrom(String origin) {
        return webTestClient.options().uri(NEW_REQUESTS_URI)
                .header(HttpHeaders.ORIGIN, origin)
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, HttpMethod.GET.name())
                .header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, HttpHeaders.AUTHORIZATION)
                .exchange();
    }

    @Test
    void preflightFromTheFrontend_isAllowed_withoutAToken() {
        preflightFrom(allowedOrigin)
                .expectStatus().isOk()
                .expectHeader().valueEquals(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, allowedOrigin);
    }

    @Test
    void preflightFromAnotherSite_isRefused() {
        preflightFrom(OTHER_ORIGIN)
                .expectStatus().isForbidden()
                .expectHeader().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN);
    }
}
