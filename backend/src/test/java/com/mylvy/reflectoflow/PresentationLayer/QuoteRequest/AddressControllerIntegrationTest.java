package com.mylvy.reflectoflow.PresentationLayer.QuoteRequest;

import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import com.mylvy.reflectoflow.BusinessLayer.Geoapify.GeoapifyClient;
import com.mylvy.reflectoflow.BusinessLayer.Geoapify.dtos.GeoapifyAddressDTO;
import com.mylvy.reflectoflow.BusinessLayer.Geoapify.dtos.GeoapifyResponseDTO;
import com.mylvy.reflectoflow.Security.Role;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.concurrent.TimeoutException;
import java.util.stream.IntStream;

import static org.mockito.Mockito.*;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "geoapify.api-key=test-api-key",
                "spring.docker.compose.enabled=false"
        }
)
@AutoConfigureWebTestClient
@ActiveProfiles("test")
class AddressControllerIntegrationTest {

    private static final String ENDPOINT =
            "/api/addresses/autocomplete";

    @Autowired
    private WebTestClient webTestClient;

    @MockitoBean
    private GeoapifyClient geoapifyClient;

    @MockitoBean
    private ReactiveJwtDecoder jwtDecoder;

    private WebTestClient.ResponseSpec autocompleteAs(Role role) {
        String token = "test-" + role.name();
        Jwt jwt = Jwt.withTokenValue(token)
                .header("alg", "RS256")
                .subject("test-user")
                .claim("role", role.name())
                .build();
        when(jwtDecoder.decode(token)).thenReturn(Mono.just(jwt));

        return webTestClient.get()
                .uri(ENDPOINT + "?text=255")
                .headers(headers -> headers.setBearerAuth(token))
                .exchange();
    }

    @Test
    void autocomplete_client_returns200() {
        when(geoapifyClient.autocomplete("255", "fr"))
                .thenReturn(Mono.just(new GeoapifyResponseDTO(List.of())));

        autocompleteAs(Role.CLIENT).expectStatus().isOk();

        verify(geoapifyClient).autocomplete("255", "fr");
    }

    @ParameterizedTest
    @EnumSource(value = Role.class, names = {"OWNER", "SUBCONTRACTOR"})
    void autocomplete_otherRoles_return403WithoutCallingGeoapify(Role role) {
        autocompleteAs(role).expectStatus().isForbidden();

        verifyNoInteractions(geoapifyClient);
    }

    private GeoapifyAddressDTO createAddress(
            String houseNumber, String street) {

        return new GeoapifyAddressDTO(
                houseNumber,
                street,
                houseNumber + " " + street,
                "Montréal",
                "Québec",
                "QC",
                "H3J 1G5",
                houseNumber + " " + street + ", Montréal",
                "building"
        );
    }

    @Test
    void autocomplete_visitorWithoutAccount_returns200() {
        when(geoapifyClient.autocomplete("255 ques", "fr"))
                .thenReturn(Mono.just(
                        new GeoapifyResponseDTO(List.of(
                                createAddress("255", "Rue Quesnel")
                        ))
                ));

        webTestClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path(ENDPOINT)
                        .queryParam("text", "255 ques")
                        .queryParam("lang", "fr")
                        .build())
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.length()").isEqualTo(1)
                .jsonPath("$[0].street")
                .isEqualTo("255 Rue Quesnel")
                .jsonPath("$[0].city")
                .isEqualTo("Montréal")
                .jsonPath("$[0].province")
                .isEqualTo("QC")
                .jsonPath("$[0].postalCode")
                .isEqualTo("H3J 1G5")
                .jsonPath("$[0].formatted")
                .isEqualTo("255 Rue Quesnel, Montréal");

        verify(geoapifyClient)
                .autocomplete("255 ques", "fr");
    }

    @Test
    void autocomplete_missingLanguage_defaultsToFrench() {
        when(geoapifyClient.autocomplete("255 ques", "fr"))
                .thenReturn(Mono.just(
                        new GeoapifyResponseDTO(List.of())
                ));

        webTestClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path(ENDPOINT)
                        .queryParam("text", "255 ques")
                        .build())
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .json("[]");

        verify(geoapifyClient)
                .autocomplete("255 ques", "fr");
    }

    @Test
    void autocomplete_englishLanguage_returns200() {
        when(geoapifyClient.autocomplete("255 Decarie", "en"))
                .thenReturn(Mono.just(
                        new GeoapifyResponseDTO(List.of(
                                createAddress(
                                        "255",
                                        "Boulevard Décarie"
                                )
                        ))
                ));

        webTestClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path(ENDPOINT)
                        .queryParam("text", "255 Decarie")
                        .queryParam("lang", "en")
                        .build())
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$[0].street")
                .isEqualTo("255 Boulevard Décarie");

        verify(geoapifyClient)
                .autocomplete("255 Decarie", "en");
    }

    @Test
    void autocomplete_textWithWhitespace_trimsText() {
        when(geoapifyClient.autocomplete("255 ques", "fr"))
                .thenReturn(Mono.just(
                        new GeoapifyResponseDTO(List.of())
                ));

        webTestClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path(ENDPOINT)
                        .queryParam("text", "  255 ques  ")
                        .queryParam("lang", "fr")
                        .build())
                .exchange()
                .expectStatus().isOk();

        verify(geoapifyClient)
                .autocomplete("255 ques", "fr");
    }

    @Test
    void autocomplete_missingText_returns400() {
        webTestClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path(ENDPOINT)
                        .queryParam("lang", "fr")
                        .build())
                .exchange()
                .expectStatus().isBadRequest();

        verifyNoInteractions(geoapifyClient);
    }

    @Test
    void autocomplete_emptyText_returns400() {
        webTestClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path(ENDPOINT)
                        .queryParam("text", "")
                        .queryParam("lang", "fr")
                        .build())
                .exchange()
                .expectStatus().isBadRequest();

        verifyNoInteractions(geoapifyClient);
    }

    @Test
    void autocomplete_blankText_returns400() {
        webTestClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path(ENDPOINT)
                        .queryParam("text", "   ")
                        .queryParam("lang", "fr")
                        .build())
                .exchange()
                .expectStatus().isBadRequest();

        verifyNoInteractions(geoapifyClient);
    }

    @Test
    void autocomplete_textTooShort_returns400() {
        webTestClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path(ENDPOINT)
                        .queryParam("text", "25")
                        .queryParam("lang", "fr")
                        .build())
                .header("Accept-Language", "fr")
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.errors[0].field").isEqualTo("text")
                .jsonPath("$.errors[0].message").isEqualTo("Saisissez entre 3 et 200 caractères pour rechercher une adresse.");

        verifyNoInteractions(geoapifyClient);
    }

    @Test
    void autocomplete_trimmedTextTooShort_returns400() {
        webTestClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path(ENDPOINT)
                        .queryParam("text", " 25 ")
                        .queryParam("lang", "fr")
                        .build())
                .exchange()
                .expectStatus().isBadRequest();

        verifyNoInteractions(geoapifyClient);
    }

    @Test
    void autocomplete_exactlyThreeCharacters_returns200() {
        when(geoapifyClient.autocomplete("255", "fr"))
                .thenReturn(Mono.just(
                        new GeoapifyResponseDTO(List.of())
                ));

        webTestClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path(ENDPOINT)
                        .queryParam("text", "255")
                        .queryParam("lang", "fr")
                        .build())
                .exchange()
                .expectStatus().isOk();

        verify(geoapifyClient)
                .autocomplete("255", "fr");
    }

    @Test
    void autocomplete_exactlyTwoHundredCharacters_returns200() {
        String text = "a".repeat(200);

        when(geoapifyClient.autocomplete(text, "fr"))
                .thenReturn(Mono.just(
                        new GeoapifyResponseDTO(List.of())
                ));

        webTestClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path(ENDPOINT)
                        .queryParam("text", text)
                        .queryParam("lang", "fr")
                        .build())
                .exchange()
                .expectStatus().isOk();

        verify(geoapifyClient)
                .autocomplete(text, "fr");
    }

    @Test
    void autocomplete_textTooLong_returns400() {
        webTestClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path(ENDPOINT)
                        .queryParam("text", "a".repeat(201))
                        .queryParam("lang", "fr")
                        .build())
                .exchange()
                .expectStatus().isBadRequest();

        verifyNoInteractions(geoapifyClient);
    }

    @Test
    void autocomplete_unsupportedLanguage_returns400() {
        webTestClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path(ENDPOINT)
                        .queryParam("text", "255 ques")
                        .queryParam("lang", "es")
                        .build())
                .header("Accept-Language", "en")
                .exchange()
                .expectStatus().isBadRequest()
                .expectBody()
                .jsonPath("$.errors[0].field").isEqualTo("lang")
                .jsonPath("$.errors[0].message").isEqualTo("Choose French (fr) or English (en).");

        verifyNoInteractions(geoapifyClient);
    }

    @Test
    void autocomplete_noResults_returnsEmptyArray() {
        when(geoapifyClient.autocomplete("unknown address", "fr"))
                .thenReturn(Mono.just(
                        new GeoapifyResponseDTO(List.of())
                ));

        webTestClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path(ENDPOINT)
                        .queryParam("text", "unknown address")
                        .queryParam("lang", "fr")
                        .build())
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .json("[]");
    }

    @Test
    void autocomplete_partialStreetSearch_filtersHouseNumbers() {
        List<GeoapifyAddressDTO> addresses = List.of(
                createAddress("255", "Rue Quesnel"),
                createAddress("2550", "Rue Sainte-Catherine"),
                createAddress("895", "Rue Belmont")
        );

        when(geoapifyClient.autocomplete("255, r", "fr"))
                .thenReturn(Mono.just(
                        new GeoapifyResponseDTO(addresses)
                ));

        webTestClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path(ENDPOINT)
                        .queryParam("text", "255, r")
                        .queryParam("lang", "fr")
                        .build())
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.length()").isEqualTo(2)
                .jsonPath("$[0].street")
                .isEqualTo("255 Rue Quesnel")
                .jsonPath("$[1].street")
                .isEqualTo("2550 Rue Sainte-Catherine");
    }

    @Test
    void autocomplete_moreThanFiveResults_returnsFive() {
        List<GeoapifyAddressDTO> addresses =
                IntStream.range(2550, 2560)
                        .mapToObj(number -> createAddress(
                                String.valueOf(number),
                                "Rue Quesnel"
                        ))
                        .toList();

        when(geoapifyClient.autocomplete("255 ques", "fr"))
                .thenReturn(Mono.just(
                        new GeoapifyResponseDTO(addresses)
                ));

        webTestClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path(ENDPOINT)
                        .queryParam("text", "255 ques")
                        .queryParam("lang", "fr")
                        .build())
                .exchange()
                .expectStatus().isOk()
                .expectBody()
                .jsonPath("$.length()").isEqualTo(5);
    }

    @Test
    void autocomplete_geoapifyTimeout_returns503() {
        when(geoapifyClient.autocomplete("255 ques", "fr"))
                .thenReturn(Mono.error(
                        new TimeoutException("Geoapify timeout")
                ));

        webTestClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path(ENDPOINT)
                        .queryParam("text", "255 ques")
                        .queryParam("lang", "fr")
                        .build())
                .exchange()
                .expectStatus().isEqualTo(503);
    }
}
