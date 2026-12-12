package com.mylvy.reflectoflow.BusinessLayer.Geopify;


import com.mylvy.reflectoflow.BusinessLayer.Geopify.dtos.GeoapifyResponseDTO;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.time.Duration;

@Component
public class GeoapifyClient {
    private final WebClient webClient;
    private final String apiKey;

    public GeoapifyClient(
            WebClient.Builder builder,
            @Value("${geoapify.base-url}") String baseUrl,
            @Value("${geoapify.api-key}") String apiKey){
        this.webClient = builder
                .baseUrl(baseUrl)
                .build();
        this.apiKey = apiKey;
    }

    public Mono<GeoapifyResponseDTO> autocomplete(
            String text, String lang) {
        return webClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path("/v1/geocode/autocomplete")
                        .queryParam("text", "{text}")
                        .queryParam("apiKey", "{apiKey}")
                        .queryParam("format", "json")
                        .queryParam("filter", "countrycode:ca")
                        .queryParam("limit", 5)
                        .queryParam("lang", "{lang}")
                        .build(text, apiKey, lang))
                .retrieve()
                .bodyToMono(GeoapifyResponseDTO.class)
                .timeout(Duration.ofSeconds(5));
    }
}
