package com.mylvy.reflectoflow.PresentationLayer.Subcontractor;

import com.mylvy.reflectoflow.BusinessLayer.SubcontractorService;
import com.mylvy.reflectoflow.util.EntityModelUtil;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/subcontractors")
public class SubcontractorController {
    private final SubcontractorService service;

    public SubcontractorController(SubcontractorService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Mono<SubcontractorResponseDTO> createSubcontractor(
            ServerWebExchange exchange, @Valid @RequestBody Mono<SubcontractorRequestDTO> request) {
        return requireOwner(exchange).then(request)
                .flatMap(body -> service.addSubcontractor(body.fullName(), body.email(), body.phone()))
                .map(EntityModelUtil::toSubcontractorResponse);
    }

    private Mono<Authentication> requireOwner(ServerWebExchange exchange) {
        return exchange.getPrincipal()
                .ofType(Authentication.class)
                .filter(user -> user.isAuthenticated() && !(user instanceof AnonymousAuthenticationToken))
                .switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.UNAUTHORIZED)))
                .filter(user -> user.getAuthorities().stream()
                        .anyMatch(authority -> "ROLE_OWNER".equals(authority.getAuthority())))
                .switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.FORBIDDEN)));
    }
}
