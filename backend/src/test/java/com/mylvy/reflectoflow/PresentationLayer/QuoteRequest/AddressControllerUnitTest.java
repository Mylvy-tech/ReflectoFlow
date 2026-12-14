package com.mylvy.reflectoflow.PresentationLayer.QuoteRequest;

import com.mylvy.reflectoflow.BusinessLayer.QuoteRequest.AddressService;
import com.mylvy.reflectoflow.PresentationLayer.QuoteRequest.dtos.AddressResponseDTO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import com.mylvy.reflectoflow.Exceptions.Exceptions.RequestValidationException;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AddressControllerUnitTest {

    @Mock
    private AddressService addressService;

    @InjectMocks
    private AddressController addressController;

    @Test
    void autocomplete_validText_returnsAddresses() {
        AddressResponseDTO address = new AddressResponseDTO(
                "255 Rue Quesnel",
                "Montréal",
                "QC",
                "H3J 1G5",
                "255 Rue Quesnel, Montréal"
        );

        when(addressService.autocomplete("255 ques", "fr"))
                .thenReturn(Mono.just(List.of(address)));

        StepVerifier.create(
                        addressController.autocomplete("255 ques", "fr"))
                .expectNext(List.of(address))
                .verifyComplete();

        verify(addressService)
                .autocomplete("255 ques", "fr");
    }

    @Test
    void autocomplete_englishLanguage_returnsAddresses() {
        when(addressService.autocomplete("255 Decarie", "en"))
                .thenReturn(Mono.just(List.of()));

        StepVerifier.create(
                        addressController.autocomplete("255 Decarie", "en"))
                .expectNext(List.of())
                .verifyComplete();

        verify(addressService)
                .autocomplete("255 Decarie", "en");
    }

    @Test
    void autocomplete_textWithWhitespace_trimsText() {
        when(addressService.autocomplete("255 ques", "fr"))
                .thenReturn(Mono.just(List.of()));

        StepVerifier.create(
                        addressController.autocomplete("  255 ques  ", "fr"))
                .expectNext(List.of())
                .verifyComplete();

        verify(addressService)
                .autocomplete("255 ques", "fr");
    }

    @Test
    void autocomplete_emptyText_throwsBadRequest() {
        RequestValidationException exception = assertThrows(
                RequestValidationException.class,
                () -> addressController.autocomplete("", "fr")
        );

        assertEquals(Map.of("text", "address.autocomplete.text"), exception.getMessageKeyByField());

        verifyNoInteractions(addressService);
    }

    @Test
    void autocomplete_blankText_throwsBadRequest() {
        RequestValidationException exception = assertThrows(
                RequestValidationException.class,
                () -> addressController.autocomplete("   ", "fr")
        );

        assertEquals(Map.of("text", "address.autocomplete.text"), exception.getMessageKeyByField());

        verifyNoInteractions(addressService);
    }

    @Test
    void autocomplete_textTooShort_throwsBadRequest() {
        RequestValidationException exception = assertThrows(
                RequestValidationException.class,
                () -> addressController.autocomplete("25", "fr")
        );

        assertEquals(Map.of("text", "address.autocomplete.text"), exception.getMessageKeyByField());

        verifyNoInteractions(addressService);
    }

    @Test
    void autocomplete_trimmedTextTooShort_throwsBadRequest() {
        RequestValidationException exception = assertThrows(
                RequestValidationException.class,
                () -> addressController.autocomplete(" 25 ", "fr")
        );

        assertEquals(Map.of("text", "address.autocomplete.text"), exception.getMessageKeyByField());

        verifyNoInteractions(addressService);
    }

    @Test
    void autocomplete_textTooLong_throwsBadRequest() {
        RequestValidationException exception = assertThrows(
                RequestValidationException.class,
                () -> addressController.autocomplete("a".repeat(201), "fr")
        );

        assertEquals(Map.of("text", "address.autocomplete.text"), exception.getMessageKeyByField());

        verifyNoInteractions(addressService);
    }

    @Test
    void autocomplete_exactlyThreeCharacters_returnsResults() {
        when(addressService.autocomplete("255", "fr"))
                .thenReturn(Mono.just(List.of()));

        StepVerifier.create(
                        addressController.autocomplete("255", "fr"))
                .expectNext(List.of())
                .verifyComplete();

        verify(addressService)
                .autocomplete("255", "fr");
    }

    @Test
    void autocomplete_exactlyTwoHundredCharacters_returnsResults() {
        String text = "a".repeat(200);

        when(addressService.autocomplete(text, "fr"))
                .thenReturn(Mono.just(List.of()));

        StepVerifier.create(
                        addressController.autocomplete(text, "fr"))
                .expectNext(List.of())
                .verifyComplete();

        verify(addressService)
                .autocomplete(text, "fr");
    }

    @Test
    void autocomplete_unsupportedLanguage_throwsBadRequest() {
        RequestValidationException exception = assertThrows(
                RequestValidationException.class,
                () -> addressController.autocomplete("255 ques", "es")
        );

        assertEquals(Map.of("lang", "address.autocomplete.lang"), exception.getMessageKeyByField());

        verifyNoInteractions(addressService);
    }

    @Test
    void autocomplete_noResults_returnsEmptyList() {
        when(addressService.autocomplete("unknown address", "fr"))
                .thenReturn(Mono.just(List.of()));

        StepVerifier.create(
                        addressController.autocomplete("unknown address", "fr"))
                .expectNext(List.of())
                .verifyComplete();
    }
}