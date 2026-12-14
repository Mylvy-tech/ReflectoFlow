package com.mylvy.reflectoflow.BusinessLayer.QuoteRequest;

import com.mylvy.reflectoflow.BusinessLayer.Geoapify.GeoapifyClient;
import com.mylvy.reflectoflow.Exceptions.Exceptions.AddressAutocompleteException;
import com.mylvy.reflectoflow.PresentationLayer.QuoteRequest.dtos.AddressResponseDTO;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClientException;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.concurrent.TimeoutException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class AddressServiceImpl implements AddressService {
    private static final Pattern HOUSE_NUMBER_PREFIX = Pattern.compile("\\d+");
    private static final Pattern DIGIT = Pattern.compile("\\d");

    private final GeoapifyClient geoapifyClient;

    public AddressServiceImpl(GeoapifyClient geoapifyClient) {
        this.geoapifyClient = geoapifyClient;
    }

    @Override
    public Mono<List<AddressResponseDTO>> autocomplete(String text, String lang){

        Matcher matcher = HOUSE_NUMBER_PREFIX.matcher(text.trim());
        String houseNumberPrefix = matcher.lookingAt() ? matcher.group() : "";

        return geoapifyClient.autocomplete(text, lang)
                .map(response -> response.results()
                        .stream()
                        .filter(address ->
                                address.houseNumber() != null
                                        && DIGIT.matcher(address.houseNumber()).find()
                                        && address.street() != null
                                        && !address.street().isBlank()
                                        && (houseNumberPrefix.isEmpty()
                                        || address.houseNumber().startsWith(houseNumberPrefix))
                        )
                        .map(address -> new AddressResponseDTO(
                                address.houseNumber() + " " + address.street(),
                                address.city(),
                                address.stateCode(),
                                address.postalCode(),
                                address.formatted()
                        ))
                        .limit(5)
                        .toList())
                .onErrorMap(
                        error -> error instanceof WebClientException || error instanceof TimeoutException,
                        error -> new AddressAutocompleteException(
                                "Address autocomplete is currently unavailable", error
                        )
                );
    }
}
