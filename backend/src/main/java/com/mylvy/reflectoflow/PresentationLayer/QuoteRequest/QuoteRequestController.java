package com.mylvy.reflectoflow.PresentationLayer.QuoteRequest;

import com.mylvy.reflectoflow.BusinessLayer.QuoteRequestService;
import com.mylvy.reflectoflow.Validation.RequestValidator;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/quote-requests")
@CrossOrigin(origins = "http://localhost:5173") // the Vue dev server
public class QuoteRequestController {

    private final QuoteRequestService quoteRequestService;

    public QuoteRequestController(QuoteRequestService quoteRequestService) {
        this.quoteRequestService = quoteRequestService;
    }

    @GetMapping
    public Flux<QuoteRequResponseModel> getAllQuoteRequests() {
        return quoteRequestService.getAllQuoteRequests();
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