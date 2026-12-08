package com.mylvy.reflectoflow.PresentationLayer.Subcontractor;

import com.mylvy.reflectoflow.BusinessLayer.SubcontractorService;
import com.mylvy.reflectoflow.MappingLayer.Subcontractor.SubcontractorRequestMapper;
import com.mylvy.reflectoflow.MappingLayer.Subcontractor.SubcontractorResponseMapper;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/subcontractors")
public class SubcontractorController {
    private static final String OWNER_ROLE = "ROLE_OWNER";
    private static final String SUBCONTRACTOR_ROLE = "ROLE_SUBCONTRACTOR";

    private final SubcontractorService service;
    private final SubcontractorRequestMapper requestMapper;
    private final SubcontractorResponseMapper responseMapper;

    public SubcontractorController(SubcontractorService service,
                                   SubcontractorRequestMapper requestMapper,
                                   SubcontractorResponseMapper responseMapper) {
        this.service = service;
        this.requestMapper = requestMapper;
        this.responseMapper = responseMapper;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Mono<SubcontractorResponseDTO> createSubcontractor(
            ServerWebExchange exchange, @Valid @RequestBody Mono<SubcontractorRequestDTO> request) {
        return requireRole(exchange, OWNER_ROLE).then(request)
                .map(requestMapper::toEntity)
                .flatMap(service::addSubcontractor)
                .map(responseMapper::toResponse);
    }

    @GetMapping("/{id}")
    public Mono<SubcontractorResponseDTO> getSubcontractor(ServerWebExchange exchange, @PathVariable int id) {
        return requireRole(exchange, OWNER_ROLE)
                .flatMap(owner -> service.getSubcontractor(id))
                .map(responseMapper::toResponse);
    }

    @GetMapping("/invitations/to-retry")
    public Flux<SubcontractorResponseDTO> listInvitationsToRetry(ServerWebExchange exchange) {
        return requireRole(exchange, OWNER_ROLE)
                .thenMany(service.listInvitationsToRetry())
                .map(responseMapper::toResponse);
    }

    @PostMapping("/{id}/invitation/retry")
    public Mono<SubcontractorResponseDTO> retryInvitation(ServerWebExchange exchange, @PathVariable int id) {
        return requireRole(exchange, OWNER_ROLE)
                .flatMap(owner -> service.retryInvitation(id))
                .map(responseMapper::toResponse);
    }

    @PostMapping("/me/account-link")
    public Mono<SubcontractorAccountLinkResponseDTO> linkAccount(ServerWebExchange exchange) {
        return requireRole(exchange, SUBCONTRACTOR_ROLE)
                .flatMap(account -> service.linkAccount(account.getName()))
                .map(responseMapper::toAccountLinkResponse);
    }

    private Mono<Authentication> requireRole(ServerWebExchange exchange, String role) {
        return exchange.getPrincipal()
                .ofType(Authentication.class)
                .filter(user -> user.isAuthenticated() && !(user instanceof AnonymousAuthenticationToken))
                .switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.UNAUTHORIZED)))
                .filter(user -> user.getAuthorities().stream()
                        .anyMatch(authority -> role.equals(authority.getAuthority())))
                .switchIfEmpty(Mono.error(new ResponseStatusException(HttpStatus.FORBIDDEN)));
    }
}
