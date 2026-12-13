package com.mylvy.reflectoflow.BusinessLayer.QuoteRequest;

import com.mylvy.reflectoflow.BusinessLayer.Geopify.GeoapifyClient;
import com.mylvy.reflectoflow.BusinessLayer.Geopify.dtos.GeoapifyAddressDTO;
import com.mylvy.reflectoflow.BusinessLayer.Geopify.dtos.GeoapifyResponseDTO;
import com.mylvy.reflectoflow.Exceptions.Exceptions.AddressAutocompleteException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.reactive.function.client.WebClientException;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.util.List;
import java.util.concurrent.TimeoutException;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AddressServiceImplTest {

    @Mock
    private GeoapifyClient geoapifyClient;

    @InjectMocks
    private AddressServiceImpl addressService;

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
    void autocomplete_validAddress_returnsAddress() {
        GeoapifyAddressDTO address =
                createAddress("255", "Rue Quesnel");

        when(geoapifyClient.autocomplete("255 ques", "fr"))
                .thenReturn(Mono.just(
                        new GeoapifyResponseDTO(List.of(address))
                ));

        StepVerifier.create(
                        addressService.autocomplete("255 ques", "fr"))
                .assertNext(results -> {
                    assertEquals(1, results.size());
                    assertEquals("255 Rue Quesnel",
                            results.getFirst().street());
                    assertEquals("Montréal",
                            results.getFirst().city());
                    assertEquals("QC",
                            results.getFirst().province());
                    assertEquals("H3J 1G5",
                            results.getFirst().postalCode());
                })
                .verifyComplete();
    }

    @Test
    void autocomplete_invalidHouseNumbers_excludesAddresses() {
        List<GeoapifyAddressDTO> addresses = List.of(
                createAddress(null, "Rue Quesnel"),
                createAddress("", "Rue Quesnel"),
                createAddress(" ", "Rue Quesnel"),
                createAddress("ABC", "Rue Quesnel")
        );

        when(geoapifyClient.autocomplete("ques", "fr"))
                .thenReturn(Mono.just(
                        new GeoapifyResponseDTO(addresses)
                ));

        StepVerifier.create(
                        addressService.autocomplete("ques", "fr"))
                .assertNext(results -> assertTrue(results.isEmpty()))
                .verifyComplete();
    }

    @Test
    void autocomplete_invalidStreets_excludesAddresses() {
        List<GeoapifyAddressDTO> addresses = List.of(
                createAddress("255", null),
                createAddress("255", ""),
                createAddress("255", " ")
        );

        when(geoapifyClient.autocomplete("255", "fr"))
                .thenReturn(Mono.just(
                        new GeoapifyResponseDTO(addresses)
                ));

        StepVerifier.create(
                        addressService.autocomplete("255", "fr"))
                .assertNext(results -> assertTrue(results.isEmpty()))
                .verifyComplete();
    }

    @Test
    void autocomplete_numericSearch_returnsMatchingHouseNumbers() {
        List<GeoapifyAddressDTO> addresses = List.of(
                createAddress("255", "Rue Quesnel"),
                createAddress("2550", "Rue Sainte-Catherine"),
                createAddress("895", "Rue Belmont")
        );

        when(geoapifyClient.autocomplete("255", "fr"))
                .thenReturn(Mono.just(
                        new GeoapifyResponseDTO(addresses)
                ));

        StepVerifier.create(
                        addressService.autocomplete("255", "fr"))
                .assertNext(results -> {
                    assertEquals(2, results.size());

                    assertTrue(results.stream().allMatch(
                            address -> address.street().startsWith("255")
                    ));
                })
                .verifyComplete();
    }

    @Test
    void autocomplete_moreThanFiveAddresses_returnsFive() {
        List<GeoapifyAddressDTO> addresses =
                IntStream.range(255, 265)
                        .mapToObj(number -> createAddress(
                                String.valueOf(number),
                                "Rue Quesnel"
                        ))
                        .toList();

        when(geoapifyClient.autocomplete("255 ques", "fr"))
                .thenReturn(Mono.just(
                        new GeoapifyResponseDTO(addresses)
                ));

        StepVerifier.create(
                        addressService.autocomplete("255 ques", "fr"))
                .assertNext(results -> assertEquals(5, results.size()))
                .verifyComplete();
    }

    @Test
    void autocomplete_emptyResponse_returnsEmptyList() {
        when(geoapifyClient.autocomplete("255 ques", "fr"))
                .thenReturn(Mono.just(
                        new GeoapifyResponseDTO(List.of())
                ));

        StepVerifier.create(
                        addressService.autocomplete("255 ques", "fr"))
                .assertNext(results -> assertTrue(results.isEmpty()))
                .verifyComplete();
    }

    @Test
    void autocomplete_webClientError_throwsAddressAutocompleteException() {
        WebClientException error =
                mock(WebClientException.class);

        when(geoapifyClient.autocomplete("255 ques", "fr"))
                .thenReturn(Mono.error(error));

        StepVerifier.create(
                        addressService.autocomplete("255 ques", "fr"))
                .expectErrorSatisfies(exception -> {
                    assertInstanceOf(
                            AddressAutocompleteException.class,
                            exception
                    );
                    assertSame(error, exception.getCause());
                })
                .verify();
    }

    @Test
    void autocomplete_timeout_throwsAddressAutocompleteException() {
        TimeoutException error = new TimeoutException();

        when(geoapifyClient.autocomplete("255 ques", "fr"))
                .thenReturn(Mono.error(error));

        StepVerifier.create(
                        addressService.autocomplete("255 ques", "fr"))
                .expectErrorSatisfies(exception -> {
                    assertInstanceOf(
                            AddressAutocompleteException.class,
                            exception
                    );
                    assertSame(error, exception.getCause());
                })
                .verify();
    }
}