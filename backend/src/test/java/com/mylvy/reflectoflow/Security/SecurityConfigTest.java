package com.mylvy.reflectoflow.Security;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import reactor.test.StepVerifier;

class SecurityConfigTest {

    private static final String ROLE_CLAIM = "role";

    private final SecurityConfig securityConfig = new SecurityConfig(ROLE_CLAIM);

    private static Jwt.Builder token() {
        return Jwt.withTokenValue("token")
                .header("alg", "RS256")
                .subject("user_123")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(60));
    }

    @Test
    void roleClaim_becomesARoleAuthority() {
        Jwt jwt = token().claim(ROLE_CLAIM, Role.OWNER.name()).build();

        StepVerifier.create(securityConfig.jwtAuthenticationConverter().convert(jwt))
                .assertNext(authentication -> assertThat(authentication.getAuthorities())
                        .extracting(GrantedAuthority::getAuthority)
                        .contains("ROLE_OWNER")
                        .noneMatch(authority -> authority.startsWith("SCOPE_")))
                .verifyComplete();
    }

    @Test
    void tokenWithoutARole_hasNoRole() {
        Jwt jwt = token().build();

        StepVerifier.create(securityConfig.jwtAuthenticationConverter().convert(jwt))
                .assertNext(authentication -> assertThat(authentication.getAuthorities())
                        .extracting(GrantedAuthority::getAuthority)
                        .noneMatch(authority -> authority.startsWith("ROLE_")))
                .verifyComplete();
    }
}
