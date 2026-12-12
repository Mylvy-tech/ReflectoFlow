package com.mylvy.reflectoflow.PresentationLayer.quotePricing;

import com.mylvy.reflectoflow.BusinessLayer.quotePricing.QuotePricingService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/quote-pricing")
public class QuotePricingController {

    private final QuotePricingService quotePricingService;

    @Autowired
    public QuotePricingController(QuotePricingService quotePricingService) {
        this.quotePricingService = quotePricingService;
    }

    @GetMapping("/film-prices")
    public Flux<FilmPriceResponseDTO> getAllFilmPrices() {
        return quotePricingService.getAllFilmPrices();
    }

    @GetMapping("/film-prices/{filmType}")
    public Mono<FilmPriceResponseDTO> getFilmPrice(
            @PathVariable String filmType) {

        return quotePricingService.getFilmPrice(filmType)
                .switchIfEmpty(Mono.error(
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Film price not found for type: " + filmType
                        )
                ));
    }

    @GetMapping("/labour-rate")
    public Mono<LabourRateResponseDTO> getLabourRate() {
        return quotePricingService.getLabourRate()
                .switchIfEmpty(Mono.error(
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Labour rate configuration not found"
                        )
                ));
    }
}