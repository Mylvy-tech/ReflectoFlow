package com.mylvy.reflectoflow.BusinessLayer.Geopify;


import com.mylvy.reflectoflow.BusinessLayer.Geopify.dtos.GeoapifyResponseDTO;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

import java.time.Duration;

@Component
public class GeoapifyClient {
    private final WebClient webClient;
    private final String apiKey;

    @Autowired
    public GeoapifyClient(
            @Value("${geoapify.base-url}") String baseUrl,
            @Value("${geoapify.api-key}") String apiKey){
        this.webClient = WebClient.builder()
                .baseUrl(baseUrl)
                .build();
        this.apiKey = apiKey;
    }

    public GeoapifyClient(WebClient webClient, String apiKey) {
        this.webClient = webClient;
        this.apiKey = apiKey;
    }

    public Mono<GeoapifyResponseDTO> autocomplete(
            String text, String lang) {

        String query = text.trim()
                .replace(",", " ")
                .replaceAll("\\s+", " ")
                .trim();

        String searchText = query.matches("\\d+(\\s+\\p{L}{1,2})?")
                ? query + " Québec Canada"
                : query;
        return webClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path("/v1/geocode/autocomplete")
                        .queryParam("text", "{text}")
                        .queryParam("apiKey", "{apiKey}")
                        .queryParam("format", "json")
                        .queryParam("filter", "countrycode:ca|circle:-73.5673,45.5017,80000")
                        .queryParam("bias", "proximity:-73.5673,45.5017")
                        .queryParam("limit", 50)
                        .queryParam("lang", "{lang}")
                        .build(searchText, apiKey, lang))
                .retrieve()
                .bodyToMono(GeoapifyResponseDTO.class)
                .timeout(Duration.ofSeconds(5));
    }
}
