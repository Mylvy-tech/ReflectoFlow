package com.mylvy.reflectoflow.PresentationLayer.QuoteRequest;

import com.mylvy.reflectoflow.BusinessLayer.QuoteRequestService;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/owner/quote-requests")
public class OwnerQuoteRequestController {

    private final QuoteRequestService quoteRequestService;

    public OwnerQuoteRequestController(QuoteRequestService quoteRequestService) {
        this.quoteRequestService = quoteRequestService;
    }

    @GetMapping(value = "/new", produces = MediaType.APPLICATION_JSON_VALUE)
    public Flux<NewQuoteRequestResponseModel> getNewQuoteRequests() {
        return quoteRequestService.getNewQuoteRequests();
    }

    @GetMapping(value = "/new/{quoteRequestId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public Mono<NewQuoteRequestResponseModel> getNewQuoteRequest(@PathVariable String quoteRequestId) {
        return quoteRequestService.getNewQuoteRequest(quoteRequestId);
    }
}
