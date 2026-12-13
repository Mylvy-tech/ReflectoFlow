package com.mylvy.reflectoflow.Validation;

import com.mylvy.reflectoflow.DataLayer.siteEvaluation.QuoteFilmType;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.SiteEvaluationSubmissionRequest;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.WindowMeasurementRequestDto;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class SiteEvaluationSubmissionValidator {
    private static final BigDecimal MIN_DIMENSION_CM = new BigDecimal("0.01");
    private static final BigDecimal MAX_DIMENSION_CM = new BigDecimal("99999.99");
    private static final BigDecimal MIN_WORK_HOURS = new BigDecimal("0.01");
    private static final BigDecimal MAX_WORK_HOURS = new BigDecimal("999.99");
    private static final int MAX_NOTES_LENGTH = 1000;
    private static final String CENTIMETRES = "cm";
    private static final String SQUARE_METRES = "m²";

    private SiteEvaluationSubmissionValidator() {
    }

    public static Map<String, String> validateRequest(SiteEvaluationSubmissionRequest request) {
        Map<String, String> errors = new LinkedHashMap<>();
        List<WindowMeasurementRequestDto> measurements = request.windowMeasurements();
        if (measurements == null || measurements.isEmpty()) {
            errors.put("windowMeasurements", "required");
        } else {
            for (int row = 0; row < measurements.size(); row++) {
                String path = "windowMeasurements[" + row + "]";
                WindowMeasurementRequestDto measurement = measurements.get(row);
                if (measurement == null) {
                    errors.put(path, "required");
                } else {
                    validateMeasurement(measurement, path, errors);
                }
            }
        }
        BigDecimal hours = request.expectedWorkHours();
        if (hours == null) {
            errors.put("expectedWorkHours", "required");
        } else if (hours.compareTo(MIN_WORK_HOURS) < 0 || hours.compareTo(MAX_WORK_HOURS) > 0) {
            errors.put("expectedWorkHours", "range");
        } else if (hasExtraPrecision(hours)) {
            errors.put("expectedWorkHours", "precision");
        }
        String notes = request.siteNotes() == null ? null : request.siteNotes().strip();
        if (notes != null && notes.codePointCount(0, notes.length()) > MAX_NOTES_LENGTH) {
            errors.put("siteNotes", "length");
        }
        return errors;
    }

    private static void validateMeasurement(WindowMeasurementRequestDto input, String path, Map<String, String> errors) {
        validateDimension(input.width(), path + ".width", errors);
        validateDimension(input.height(), path + ".height", errors);
        if (!CENTIMETRES.equals(input.lengthUnit())) {
            errors.put(path + ".lengthUnit", "unit");
        }

        BigDecimal quantity = input.quantity();
        if (quantity == null) {
            errors.put(path + ".quantity", "required");
        } else if (quantity.signum() <= 0) {
            errors.put(path + ".quantity", "positive");
        } else if (quantity.stripTrailingZeros().scale() > 0 || quantity.compareTo(BigDecimal.valueOf(Integer.MAX_VALUE)) > 0) {
            errors.put(path + ".quantity", "whole");
        }

        String film = input.recommendedFilm();
        if (film == null || film.isBlank()) {
            errors.put(path + ".recommendedFilm", "required");
        } else {
            try {
                QuoteFilmType.valueOf(film);
            } catch (IllegalArgumentException unsupportedFilm) {
                errors.put(path + ".recommendedFilm", "unsupported");
            }
        }
        if (input.materialAmount() != null && !SQUARE_METRES.equals(input.materialUnit())) {
            errors.put(path + ".materialUnit", "unit");
        }
    }

    private static void validateDimension(BigDecimal value, String field, Map<String, String> errors) {
        if (value == null) {
            errors.put(field, "required");
        } else if (value.signum() <= 0) {
            errors.put(field, "positive");
        } else if (value.compareTo(MIN_DIMENSION_CM) < 0 || value.compareTo(MAX_DIMENSION_CM) > 0) {
            errors.put(field, "range");
        } else if (hasExtraPrecision(value)) {
            errors.put(field, "precision");
        }
    }

    private static boolean hasExtraPrecision(BigDecimal value) {
        return value.stripTrailingZeros().scale() > 2;
    }
}
