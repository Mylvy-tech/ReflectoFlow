package com.mylvy.reflectoflow.configuration;

import com.mylvy.reflectoflow.Email.EmailSender;
import com.mylvy.reflectoflow.Email.LoggingEmailSender;
import com.mylvy.reflectoflow.Email.ResendEmailSender;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.web.reactive.function.client.WebClient;

// Chooses how emails go out: with Resend when there is a key, in the log when there is none.
@Configuration
public class EmailConfig {

    @Bean
    public EmailSender emailSender(@Value("${app.email.resend-api-key}") String apiKey,
                                   @Value("${app.email.resend-url}") String resendUrl,
                                   @Value("${app.email.from}") String from) {
        if (apiKey == null || apiKey.isBlank()) {
            return new LoggingEmailSender();
        }
        WebClient webClient = WebClient.builder()
                .baseUrl(resendUrl)
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
                .build();
        return new ResendEmailSender(webClient, from);
    }
}
