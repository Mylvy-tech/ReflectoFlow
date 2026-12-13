
package com.mylvy.reflectoflow.PresentationLayer.quotePricing;

import com.mylvy.reflectoflow.BusinessLayer.quotePricing.QuotePricingService;
import com.mylvy.reflectoflow.Exceptions.Exceptions.ResourceNotFoundException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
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
                        new ResourceNotFoundException(
                                "Film price not found for type: " + filmType
                        )
                ));
    }

    @GetMapping("/labour-rate")
    public Mono<LabourRateResponseDTO> getLabourRate() {
        return quotePricingService.getLabourRate()
                .switchIfEmpty(Mono.error(
                        new ResourceNotFoundException(
                                "Labour rate configuration not found"
                        )
                ));
    }
}
