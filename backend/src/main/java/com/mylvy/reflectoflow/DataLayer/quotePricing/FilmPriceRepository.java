package com.mylvy.reflectoflow.DataLayer.quotePricing;

import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface FilmPriceRepository
        extends ReactiveCrudRepository<FilmPrice, Integer> {

    Mono<FilmPrice> findByFilmPriceIdentifier(String filmPriceIdentifier);

    Mono<FilmPrice> findByFilmType(String filmType);

    Flux<FilmPrice> findAllByOrderByFilmTypeAsc();
}