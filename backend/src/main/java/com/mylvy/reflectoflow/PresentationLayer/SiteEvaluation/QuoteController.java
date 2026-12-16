package com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation;

import com.mylvy.reflectoflow.BusinessLayer.QuoteService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

@RestController
@RequiredArgsConstructor
public class QuoteController {
    private final QuoteService service;

    @GetMapping("/api/quotes/{id}")
    public Mono<QuoteReview> review(@PathVariable int id, @AuthenticationPrincipal Jwt jwt) {
        return service.review(id, jwt.getSubject());
    }

    @PostMapping("/api/quotes/{id}/send")
    public Mono<QuoteReview> send(@PathVariable int id, @AuthenticationPrincipal Jwt jwt) {
        return service.send(id, jwt.getSubject());
    }

    @GetMapping("/api/tracking/{token}/quote")
    public Mono<QuoteReview> clientQuote(@PathVariable String token) {
        return service.clientQuote(token);
    }
}
