package com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation;

import java.math.BigDecimal;

public record WindowMeasurementRequestDto(String location, BigDecimal width, BigDecimal height, String lengthUnit,
                                          BigDecimal quantity, String surfaceType, String recommendedFilm,
                                          BigDecimal materialAmount, String materialUnit) {
}
