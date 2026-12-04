package com.mylvy.reflectoflow.Validation;

import com.mylvy.reflectoflow.Exceptions.Exceptions.RequestValidationException;
import com.mylvy.reflectoflow.PresentationLayer.QuoteRequest.QuoteRequRequestModel;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.UnaryOperator;
import java.util.regex.Pattern;
import reactor.core.publisher.Mono;
public class RequestValidator {

    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final Pattern PHONE = Pattern.compile("^\\d{10}$");
    private static final Pattern POSTAL_CODE = Pattern.compile("^[A-Za-z]\\d[A-Za-z][ -]?\\d[A-Za-z]\\d$");

    private RequestValidator() {
    }

    public static UnaryOperator<Mono<QuoteRequRequestModel>> validateBody() {
        return requestModelMono -> requestModelMono.flatMap(model -> {
            Map<String, String> errors = findErrors(model);
            if (errors.isEmpty()) {
                return Mono.just(model);
            }
            return Mono.error(new RequestValidationException(errors));
        });
    }

    // field name -> message key (the texts are in messages.properties and messages_fr.properties)
    private static Map<String, String> findErrors(QuoteRequRequestModel model) {
        Map<String, String> errors = new LinkedHashMap<>();

        // Contact details
        checkText(errors, "name", model.getName(), 100);
        checkFormat(errors, "email", model.getEmail(), EMAIL, 254);
        checkFormat(errors, "phone", model.getPhone(), PHONE, 10);

        // Site address
        checkText(errors, "street", model.getStreet(), 255);
        checkText(errors, "city", model.getCity(), 100);
        checkText(errors, "province", model.getProvince(), 50);
        checkFormat(errors, "postalCode", model.getPostalCode(), POSTAL_CODE, 10);

        // The project
        if (model.getProjectType() == null) {
            errors.put("projectType", key("projectType", "required"));
        }

        Integer windowCount = model.getRequestedWindowCount();
        if (windowCount == null) {
            errors.put("requestedWindowCount", key("requestedWindowCount", "required"));
        } else if (windowCount < 1) {
            errors.put("requestedWindowCount", key("requestedWindowCount", "min"));
        }

        // Optional fields: only checked when the Visitor filled them in
        if (isTooLong(model.getDesiredFilm(), 100)) {
            errors.put("desiredFilm", key("desiredFilm", "tooLong"));
        }
        if (isTooLong(model.getProjectDescription(), 2000)) {
            errors.put("projectDescription", key("projectDescription", "tooLong"));
        }
        Integer privacy = model.getPrivacyImportance();
        if (privacy != null && (privacy < 1 || privacy > 5)) {
            errors.put("privacyImportance", key("privacyImportance", "range"));
        }

        return errors;
    }

    // Required text: not empty, not too long
    private static void checkText(Map<String, String> errors, String field, String value, int maxLength) {
        if (value == null || value.isBlank()) {
            errors.put(field, key(field, "required"));
        } else if (value.trim().length() > maxLength) {
            errors.put(field, key(field, "tooLong"));
        }
    }

    // Required text with a format (email, phone, postal code)
    private static void checkFormat(Map<String, String> errors, String field, String value, Pattern pattern, int maxLength) {
        if (value == null || value.isBlank()) {
            errors.put(field, key(field, "required"));
        } else if (value.trim().length() > maxLength || !pattern.matcher(value.trim()).matches()) {
            errors.put(field, key(field, "invalid"));
        }
    }

    private static boolean isTooLong(String value, int maxLength) {
        return value != null && value.trim().length() > maxLength;
    }

    private static String key(String field, String problem) {
        return "quoteRequest." + field + "." + problem;
    }
}
