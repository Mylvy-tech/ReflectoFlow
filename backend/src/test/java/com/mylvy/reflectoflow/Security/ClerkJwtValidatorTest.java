package com.mylvy.reflectoflow.Security;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;

class ClerkJwtValidatorTest {

    private ClerkJwtValidator validator;

    @BeforeEach
    void setUp() {
        validator = new ClerkJwtValidator();

        ReflectionTestUtils.setField(
                validator,
                "authorizedOrigins",
                "http://localhost:5173, http://localhost:4174"
        );
    }

    private Jwt createJwt(String origin, String role) {
        Jwt.Builder builder = Jwt.withTokenValue("test-token")
                .header("alg", "RS256")
                .subject("user_test_123");

        if (origin != null) {
            builder.claim("azp", origin);
        }

        if (role != null) {
            builder.claim("role", role);
        }

        return builder.build();
    }

    private void assertInvalidToken(
            OAuth2TokenValidatorResult result,
            String expectedMessage
    ) {
        assertTrue(result.hasErrors());
        assertEquals(1, result.getErrors().size());

        OAuth2Error error = result.getErrors()
                .iterator()
                .next();

        assertEquals("invalid_token", error.getErrorCode());
        assertEquals(expectedMessage, error.getDescription());
    }

    @Test
    void validOwnerRole_isAccepted() {
        Jwt jwt = createJwt(
                "http://localhost:5173",
                "OWNER"
        );

        assertFalse(validator.validate(jwt).hasErrors());
    }

    @Test
    void validClientRole_isAccepted() {
        Jwt jwt = createJwt(
                "http://localhost:5173",
                "CLIENT"
        );

        assertFalse(validator.validate(jwt).hasErrors());
    }

    @Test
    void validSubcontractorRole_isAccepted() {
        Jwt jwt = createJwt(
                "http://localhost:5173",
                "SUBCONTRACTOR"
        );

        assertFalse(validator.validate(jwt).hasErrors());
    }

    @Test
    void playwrightOrigin_isAccepted() {
        Jwt jwt = createJwt(
                "http://localhost:4174",
                "CLIENT"
        );

        assertFalse(validator.validate(jwt).hasErrors());
    }

    @Test
    void unauthorizedOrigin_isRejected() {
        Jwt jwt = createJwt(
                "https://unauthorized.example.com",
                "CLIENT"
        );

        assertInvalidToken(
                validator.validate(jwt),
                "Invalid authorized origin."
        );
    }

    @Test
    void missingOrigin_isRejected() {
        Jwt jwt = createJwt(null, "CLIENT");

        assertInvalidToken(
                validator.validate(jwt),
                "Invalid authorized origin."
        );
    }

    @Test
    void emptyOrigin_isRejected() {
        Jwt jwt = createJwt("", "CLIENT");

        assertInvalidToken(
                validator.validate(jwt),
                "Invalid authorized origin."
        );
    }

    @Test
    void incorrectPort_isRejected() {
        Jwt jwt = createJwt(
                "http://localhost:9999",
                "CLIENT"
        );

        assertInvalidToken(
                validator.validate(jwt),
                "Invalid authorized origin."
        );
    }

    @Test
    void missingRole_isRejected() {
        Jwt jwt = createJwt(
                "http://localhost:5173",
                null
        );

        assertInvalidToken(
                validator.validate(jwt),
                "No account role assigned."
        );
    }

    @Test
    void emptyRole_isRejected() {
        Jwt jwt = createJwt(
                "http://localhost:5173",
                ""
        );

        assertInvalidToken(
                validator.validate(jwt),
                "No account role assigned."
        );
    }

    @Test
    void blankRole_isRejected() {
        Jwt jwt = createJwt(
                "http://localhost:5173",
                "   "
        );

        assertInvalidToken(
                validator.validate(jwt),
                "No account role assigned."
        );
    }

    @Test
    void unknownRole_isRejected() {
        Jwt jwt = createJwt(
                "http://localhost:5173",
                "ADMIN"
        );

        assertInvalidToken(
                validator.validate(jwt),
                "Invalid account role."
        );
    }

    @Test
    void lowercaseRole_isRejected() {
        Jwt jwt = createJwt(
                "http://localhost:5173",
                "client"
        );

        assertInvalidToken(
                validator.validate(jwt),
                "Invalid account role."
        );
    }

    @Test
    void visitorRole_isRejected() {
        Jwt jwt = createJwt(
                "http://localhost:5173",
                "VISITOR"
        );

        assertInvalidToken(
                validator.validate(jwt),
                "Invalid account role."
        );
    }

    @Test
    void invalidOrigin_isRejectedBeforeInvalidRole() {
        Jwt jwt = createJwt(
                "https://unauthorized.example.com",
                "ADMIN"
        );

        assertInvalidToken(
                validator.validate(jwt),
                "Invalid authorized origin."
        );
    }
}