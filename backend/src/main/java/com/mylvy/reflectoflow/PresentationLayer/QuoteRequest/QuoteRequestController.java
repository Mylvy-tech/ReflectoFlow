package com.mylvy.reflectoflow.PresentationLayer.QuoteRequest;

import com.mylvy.reflectoflow.BusinessLayer.QuoteRequestService;
import com.mylvy.reflectoflow.BusinessLayer.SupportedLanguage;
import com.mylvy.reflectoflow.Validation.RequestValidator;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.core.context.SecurityContext;

@RestController
@RequestMapping("/api/quote-requests")
public class QuoteRequestController {

    private final QuoteRequestService quoteRequestService;

    public QuoteRequestController(QuoteRequestService quoteRequestService) {
        this.quoteRequestService = quoteRequestService;
    }


    @PreAuthorize("isAnonymous() or hasRole('CLIENT')")
    @ResponseStatus(HttpStatus.CREATED)
    @PostMapping
    public Mono<QuoteRequResponseModel> createQuoteRequest(
            @RequestBody Mono<QuoteRequRequestModel> requestModelMono,
            ServerWebExchange exchange) {
        // The language of the Accept-Language header ("fr" when missing or not supported)
        String language = SupportedLanguage.from(exchange.getLocaleContext().getLocale());
        return requestModelMono
                .transform(RequestValidator.validateBody())
                .flatMap(requestModel -> quoteRequestService.createQuoteRequest(Mono.just(requestModel), language));
    }
}