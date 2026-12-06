package com.mylvy.reflectoflow.Security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

import static org.springframework.security.oauth2.core.OAuth2TokenValidatorResult.failure;
import static org.springframework.security.oauth2.core.OAuth2TokenValidatorResult.success;

@Component
public class ClerkJwtValidator implements OAuth2TokenValidator<Jwt> {

    @Value("${clerk.authorized-origin}")
    private String authorizedOrigin;

    @Override
    public OAuth2TokenValidatorResult validate(Jwt jwt){

        // Frontend origin
        String origin = jwt.getClaimAsString("azp");

        if(!authorizedOrigin.equals(origin)) {
            return failure(
                    new OAuth2Error(
                            "invalid_token",
                            "Invalid authorized origin.",
                            null
                    )
            );
        }

        String role = jwt.getClaimAsString("role");

        if(role == null || role.isBlank()){
            return failure(
                    new OAuth2Error(
                            "invalid_token",
                            "No account role assigned.",
                            null
                    )
            );
        }

        try {
            Role.valueOf(role);
        } catch (IllegalArgumentException e) {
            return failure(
                    new OAuth2Error(
                            "invalid_token",
                            "Invalid account role.",
                            null
                    )
            );
        }

        return success();
    }
}
