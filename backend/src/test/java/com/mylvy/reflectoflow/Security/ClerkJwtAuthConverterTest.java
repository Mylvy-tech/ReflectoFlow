package com.mylvy.reflectoflow.Security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import reactor.test.StepVerifier;

import static org.junit.jupiter.api.Assertions.*;

class ClerkJwtAuthConverterTest {

    private ClerkJwtAuthConverter converter;

    @BeforeEach
    void setUp() {
        converter = new ClerkJwtAuthConverter();
    }

    private Jwt createJwt(String role) {

        Jwt.Builder builder = Jwt.withTokenValue("test-token")
                .header("alg", "RS256")
                .subject("user_test_123");

        if (role != null) {
            builder.claim("role", role);
        }

        return builder.build();
    }

    private void assertRole(String role) {

        Jwt jwt = createJwt(role);

        StepVerifier.create(converter.convert(jwt))
                .assertNext(authentication -> {

                    assertInstanceOf(
                            JwtAuthenticationToken.class,
                            authentication
                    );

                    assertEquals(
                            1,
                            authentication.getAuthorities().size()
                    );

                    assertTrue(
                            authentication.getAuthorities().contains(
                                    new SimpleGrantedAuthority("ROLE_" + role)
                            )
                    );

                    assertEquals(
                            "user_test_123",
                            authentication.getName()
                    );

                    assertTrue(authentication.isAuthenticated());
                })
                .verifyComplete();
    }

    private void assertNoAuthorities(String role) {

        Jwt jwt = createJwt(role);

        StepVerifier.create(converter.convert(jwt))
                .assertNext(authentication ->
                        assertTrue(
                                authentication.getAuthorities().isEmpty()
                        )
                )
                .verifyComplete();
    }

    @Test
    void ownerRole_isConvertedToOwnerAuthority() {
        assertRole("OWNER");
    }

    @Test
    void clientRole_isConvertedToClientAuthority() {
        assertRole("CLIENT");
    }

    @Test
    void subcontractorRole_isConvertedToSubcontractorAuthority() {
        assertRole("SUBCONTRACTOR");
    }

    @Test
    void missingRole_returnsNoAuthorities() {
        assertNoAuthorities(null);
    }

    @Test
    void emptyRole_returnsNoAuthorities() {
        assertNoAuthorities("");
    }

    @Test
    void blankRole_returnsNoAuthorities() {
        assertNoAuthorities("   ");
    }

    @Test
    void authentication_preservesOriginalJwt() {

        Jwt jwt = createJwt("CLIENT");

        StepVerifier.create(converter.convert(jwt))
                .assertNext(authentication -> {

                    JwtAuthenticationToken token =
                            assertInstanceOf(
                                    JwtAuthenticationToken.class,
                                    authentication
                            );

                    assertSame(jwt, token.getToken());
                })
                .verifyComplete();
    }
}