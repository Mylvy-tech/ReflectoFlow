package com.mylvy.reflectoflow.DataLayer.quotePricing;

import lombok.Getter;
import org.springframework.data.relational.core.mapping.Column;

import java.util.UUID;

@Getter
public class FilmPriceIdentifier {

    @Column("film_price_identifier")
    private String filmPriceIdentifier;

    public FilmPriceIdentifier(){
        this.filmPriceIdentifier = UUID.randomUUID().toString();
    }

    public FilmPriceIdentifier(String filmPriceID){
        this.filmPriceIdentifier = filmPriceID;
    }


}
