package com.mylvy.reflectoflow.PresentationLayer.SubcontractorWork;

import com.mylvy.reflectoflow.DataLayer.siteEvaluation.QuoteFilmType;
import java.math.BigDecimal;

public record WindowMeasurementResponseModel(
        String location,
        BigDecimal width,
        BigDecimal height,
        String lengthUnit,
        int quantity,
        String surfaceType,
        QuoteFilmType recommendedFilm,
        BigDecimal materialAmount,
        String materialUnit) {
}
