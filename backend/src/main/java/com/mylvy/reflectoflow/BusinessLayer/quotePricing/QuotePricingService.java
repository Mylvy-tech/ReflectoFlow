package com.mylvy.reflectoflow.BusinessLayer.quotePricing;

import com.mylvy.reflectoflow.PresentationLayer.quotePricing.FilmPriceResponseDTO;
import com.mylvy.reflectoflow.PresentationLayer.quotePricing.LabourRateResponseDTO;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface QuotePricingService {
    Flux<FilmPriceResponseDTO> getAllFilmPrices();

    Mono<FilmPriceResponseDTO> getFilmPrice(String filmType);

    Mono<LabourRateResponseDTO> getLabourRate();
}
