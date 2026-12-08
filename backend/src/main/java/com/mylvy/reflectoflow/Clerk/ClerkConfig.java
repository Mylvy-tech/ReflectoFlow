package com.mylvy.reflectoflow.Clerk;

import com.clerk.backend_api.Clerk;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ClerkConfig {

    @Bean
    public Clerk clerk(@Value("${clerk.secret-key}") String secretKey) {
        return Clerk.builder()
                .bearerAuth(secretKey)
                .build();
    }
}
