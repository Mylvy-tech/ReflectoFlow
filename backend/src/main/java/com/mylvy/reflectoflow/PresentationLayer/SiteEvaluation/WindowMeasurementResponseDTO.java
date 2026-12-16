package com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation;

import com.mylvy.reflectoflow.DataLayer.siteEvaluation.QuoteFilmType;

import java.math.BigDecimal;

public record WindowMeasurementResponseDTO(
        Integer id,
        String location,
        BigDecimal width,
        BigDecimal height,
        int quantity,
        String surfaceType,
        QuoteFilmType recommendedFilm,
        BigDecimal materialAmount,
        String materialUnit
) {
}