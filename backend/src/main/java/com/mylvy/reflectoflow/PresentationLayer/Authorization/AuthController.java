package com.mylvy.reflectoflow.PresentationLayer.Authorization;


import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    @GetMapping("/me")
    public Mono<AuthResponseDTO> getCurrentUser(
            @AuthenticationPrincipal Jwt jwt
    ){
        return Mono.just(
                new AuthResponseDTO(
                        jwt.getSubject(),
                        jwt.getClaimAsString("role")
                )
        );
    }

    @PreAuthorize("hasRole('OWNER')")
    @GetMapping("/owner")
    public Mono<String> ownerOnly() {
        return Mono.just("Owner access granted");
    }

    @PreAuthorize("hasRole('SUBCONTRACTOR')")
    @GetMapping("/subcontractor")
    public Mono<String> subcontractorOnly() {
        return Mono.just("Subcontractor access granted");
    }

    @PreAuthorize("hasRole('CLIENT')")
    @GetMapping("/client")
    public Mono<String> clientOnly() {
        return Mono.just("Client access granted");
    }

    @PreAuthorize("isAnonymous()")
    @GetMapping("/visitor")
    public Mono<String> visitor() {
        return Mono.just("Anonymous access");
    }
}
