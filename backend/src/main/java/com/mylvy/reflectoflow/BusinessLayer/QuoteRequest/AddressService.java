package com.mylvy.reflectoflow.BusinessLayer.QuoteRequest;

import com.mylvy.reflectoflow.PresentationLayer.QuoteRequest.dtos.AddressResponseDTO;
import reactor.core.publisher.Mono;

import java.util.List;

public interface AddressService {
    Mono<List<AddressResponseDTO>> autocomplete (String text, String lang);

}
