package com.mylvy.reflectoflow.PresentationLayer.QuoteRequest;

import com.mylvy.reflectoflow.BusinessLayer.QuoteRequestService;
import com.mylvy.reflectoflow.Validation.RequestValidator;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/quote-requests")
@CrossOrigin(origins = "${app.cors.allowed-origin}") // the Vue dev server
public class QuoteRequestController {

    private final QuoteRequestService quoteRequestService;

    public QuoteRequestController(QuoteRequestService quoteRequestService) {
        this.quoteRequestService = quoteRequestService;
    }


    @ResponseStatus(HttpStatus.CREATED)
    @PostMapping
    public Mono<QuoteRequResponseModel> createQuoteRequest(
            @RequestBody Mono<QuoteRequRequestModel> requestModelMono) {
        return requestModelMono
                .transform(RequestValidator.validateBody())
                .flatMap(requestModel -> quoteRequestService.createQuoteRequest(Mono.just(requestModel)));
    }

}