package com.mylvy.reflectoflow.Clerk;

import com.clerk.backend_api.Clerk;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ClerkConfig {

    @Bean
    public Clerk clerk(){
        return Clerk.builder()
                .bearerAuth(System.getenv("CLERK_SECRET_KEY"))
                .build();
    }

}
