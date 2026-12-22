package com.mylvy.reflectoflow.PresentationLayer.ClientQuote;

import com.mylvy.reflectoflow.BusinessLayer.ClientQuoteService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

// US-18 (RFS-19): a signed-in Client reads and approves their own quote
@RestController
@RequestMapping("/api/client/quotes")
@PreAuthorize("hasRole('CLIENT')")
public class ClientQuoteController {

    private final ClientQuoteService clientQuoteService;

    public ClientQuoteController(ClientQuoteService clientQuoteService) {
        this.clientQuoteService = clientQuoteService;
    }

    @GetMapping("/{quoteId}")
    public Mono<ClientQuoteResponseModel> getQuote(@PathVariable int quoteId, @AuthenticationPrincipal Jwt jwt) {
        return clientQuoteService.getQuote(quoteId, jwt.getSubject());
    }

    @PostMapping("/{quoteId}/approval")
    public Mono<ClientQuoteResponseModel> approve(@PathVariable int quoteId, @AuthenticationPrincipal Jwt jwt) {
        return clientQuoteService.approve(quoteId, jwt.getSubject());
    }
}
