package com.mylvy.reflectoflow.MappingLayer.quotePricing;

import com.mylvy.reflectoflow.DataLayer.quotePricing.FilmPrice;
import com.mylvy.reflectoflow.PresentationLayer.quotePricing.FilmPriceResponseDTO;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Mappings;

@Mapper(componentModel = "spring")
public interface FilmPriceResponseMapper {

    @Mappings({
            @Mapping(source = "filmPriceIdentifier.filmPriceIdentifier", target = "filmPriceIdentifier"),
            @Mapping(source = "filmType", target = "filmType"),
            @Mapping(source = "pricePerSqm", target = "pricePerSqm")
    })
    FilmPriceResponseDTO toResponseDTO(FilmPrice filmPrice);

}