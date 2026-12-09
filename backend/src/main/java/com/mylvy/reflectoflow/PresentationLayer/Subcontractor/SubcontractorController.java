package com.mylvy.reflectoflow.PresentationLayer.Subcontractor;

import com.mylvy.reflectoflow.BusinessLayer.SubcontractorService;
import com.mylvy.reflectoflow.MappingLayer.Subcontractor.SubcontractorRequestMapper;
import com.mylvy.reflectoflow.MappingLayer.Subcontractor.SubcontractorResponseMapper;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/subcontractors")
public class SubcontractorController {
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
            @Valid @RequestBody Mono<SubcontractorRequestDTO> request) {
        return request
                .map(requestMapper::toEntity)
                .flatMap(service::addSubcontractor)
                .map(responseMapper::toResponse);
    }

    @GetMapping("/{id}")
    public Mono<SubcontractorResponseDTO> getSubcontractor(@PathVariable int id) {
        return service.getSubcontractor(id)
                .map(responseMapper::toResponse);
    }

    @GetMapping("/invitations/to-retry")
    public Flux<SubcontractorResponseDTO> listInvitationsToRetry() {
        return service.listInvitationsToRetry()
                .map(responseMapper::toResponse);
    }

    @PostMapping("/{id}/invitation/retry")
    public Mono<SubcontractorResponseDTO> retryInvitation(@PathVariable int id) {
        return service.retryInvitation(id)
                .map(responseMapper::toResponse);
    }

    @PostMapping("/me/account-link")
    public Mono<SubcontractorAccountLinkResponseDTO> linkAccount(@AuthenticationPrincipal Jwt jwt) {
        return service.linkAccount(jwt.getSubject())
                .map(responseMapper::toAccountLinkResponse);
    }
}
