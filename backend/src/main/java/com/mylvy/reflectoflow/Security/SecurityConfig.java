package com.mylvy.reflectoflow.Security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableReactiveMethodSecurity;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusReactiveJwtDecoder;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.reactive.CorsConfigurationSource;
import org.springframework.web.cors.reactive.UrlBasedCorsConfigurationSource;

import java.util.Arrays;
import java.util.List;

@Configuration
@EnableWebFluxSecurity
@EnableReactiveMethodSecurity
public class SecurityConfig {

    @Value("${spring.security.oauth2.resourceserver.jwt.issuer-uri}")
    private String issuer;

    @Value("${spring.security.oauth2.resourceserver.jwt.jwk-set-uri}")
    private String jwksUrl;

    @Value("${app.cors.allowed-origin}")
    private String allowedOrigins;

    @Bean
    public ReactiveJwtDecoder jwtDecoder(ClerkJwtValidator validator) {
        NimbusReactiveJwtDecoder decoder = NimbusReactiveJwtDecoder.withJwkSetUri(jwksUrl).build();

        decoder.setJwtValidator(
                new DelegatingOAuth2TokenValidator<>(
                        JwtValidators.createDefaultWithIssuer(issuer),
                        validator
                )
        );

        return decoder;
    }


    @Bean
    public SecurityWebFilterChain securityWebFilterChain(
            ServerHttpSecurity http,
            ClerkJwtAuthConverter converter
            ){
        return http
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .cors(Customizer.withDefaults())
                .anonymous(Customizer.withDefaults())
                .authorizeExchange(exchange -> exchange
                        .pathMatchers("/api/public/**").permitAll()
                        .pathMatchers("/api/owner/**", "/api/projects", "/api/projects/*", "/api/projects/*/quote",
                                "/api/projects/*/available-subcontractors")
                        .hasRole(Role.OWNER.name())
                        .pathMatchers(HttpMethod.GET, "/api/auth/visitor").permitAll()
                        .pathMatchers(HttpMethod.POST, "/api/quote-requests").permitAll()
                        .pathMatchers(HttpMethod.GET, "/api/addresses/autocomplete").permitAll()
                        .pathMatchers(HttpMethod.GET, "/api/tracking/*").permitAll()

                        .pathMatchers("/api/quote-pricing/**").hasRole(Role.OWNER.name())

                        .pathMatchers(HttpMethod.POST, "/api/subcontractors/me/account-link")
                        .hasRole(Role.SUBCONTRACTOR.name())
                        .pathMatchers("/api/subcontractors/me/**").hasRole(Role.SUBCONTRACTOR.name())
                        .pathMatchers("/api/site-evaluations/**").hasRole(Role.SUBCONTRACTOR.name())
                        .pathMatchers("/api/client/**").hasRole(Role.CLIENT.name())
                        .pathMatchers("/api/subcontractors", "/api/subcontractors/**").hasRole(Role.OWNER.name())
                        .anyExchange().authenticated()
                )
                .oauth2ResourceServer(oauth -> oauth
                        .jwt(jwt -> jwt
                                .jwtAuthenticationConverter(converter))
                )
                .build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource(){
        CorsConfiguration config = new CorsConfiguration();

        config.setAllowedOrigins(
                Arrays.stream(allowedOrigins.split(","))
                        .map(String::trim)
                        .toList()
        );

        config.setAllowedMethods(List.of(
                "GET","POST","PUT","PATCH","DELETE","OPTIONS"
        ));

        config.addAllowedHeader("*");

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();

        source.registerCorsConfiguration("/api/**", config);

        return source;
    }
}
