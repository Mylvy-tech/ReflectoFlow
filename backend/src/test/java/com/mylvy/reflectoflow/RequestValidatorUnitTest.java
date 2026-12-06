package com.mylvy.reflectoflow;


import static org.assertj.core.api.Assertions.assertThat;

import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequestObjective;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.RequestedProjectType;
import com.mylvy.reflectoflow.Exceptions.Exceptions.RequestValidationException;
import com.mylvy.reflectoflow.PresentationLayer.QuoteRequest.QuoteRequRequestModel;
import java.util.Map;

import com.mylvy.reflectoflow.Validation.RequestValidator;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;

class RequestValidatorUnitTest {

    private QuoteRequRequestModel valid() {
        return new QuoteRequRequestModel(
                "Marie Tremblay", "marie@example.com", "5145551234",
                "123 Rue Principale", "Chambly", "QC", "J3L 1A1",
                RequestedProjectType.RESIDENTIAL, 6,
                null, null, null, null);
    }

    /** Runs the validator. Returns the invalid fields (field -> message key), empty when the request is valid. */
    private Map<String, String> invalidFields(QuoteRequRequestModel model) {
        try {
            Mono.just(model).transform(RequestValidator.validateBody()).block();
            return Map.of();
        } catch (RequestValidationException ex) {
            return ex.getMessageKeyByField();
        }
    }

    @Test
    void validRequest_withOnlyRequiredFields_hasNoError() {
        assertThat(invalidFields(valid())).isEmpty();
    }

    @Test
    void validRequest_withEveryOptionalField_hasNoError() {
        QuoteRequRequestModel model = new QuoteRequRequestModel(
                "Marie Tremblay", "marie@example.com", "5145551234",
                "123 Rue Principale", "Chambly", "QC", "J3L1A1",
                RequestedProjectType.OFFICE, 12,
                QuoteRequestObjective.PRIVACY, "Frosted", 5, "Street-facing windows");

        assertThat(invalidFields(model)).isEmpty();
    }

    @Test
    void emptyRequest_failsOnEveryRequiredField_andOnNoOptionalField() {
        Map<String, String> errors = invalidFields(new QuoteRequRequestModel());

        assertThat(errors).containsOnlyKeys(
                "name", "email", "phone", "street", "city", "province", "postalCode",
                "projectType", "requestedWindowCount");
        assertThat(errors.get("name")).isEqualTo("quoteRequest.name.required");
    }

    @Test
    void blankText_isRejected_asRequired() {
        QuoteRequRequestModel model = valid();
        model.setName("   ");

        Map<String, String> errors = invalidFields(model);

        assertThat(errors).containsOnlyKeys("name");
        assertThat(errors.get("name")).isEqualTo("quoteRequest.name.required");
    }

    @Test
    void wrongFormats_areRejected_withOneMessagePerField() {
        QuoteRequRequestModel model = valid();
        model.setEmail("not-an-email");
        model.setPhone("12345");
        model.setPostalCode("12345");
        model.setRequestedWindowCount(0);
        model.setPrivacyImportance(6);

        Map<String, String> errors = invalidFields(model);

        assertThat(errors).containsOnlyKeys(
                "email", "phone", "postalCode", "requestedWindowCount", "privacyImportance");
        assertThat(errors.get("email")).isEqualTo("quoteRequest.email.invalid");
        assertThat(errors.get("requestedWindowCount")).isEqualTo("quoteRequest.requestedWindowCount.min");
        assertThat(errors.get("privacyImportance")).isEqualTo("quoteRequest.privacyImportance.range");
    }

    @Test
    void phone_withFormattingCharacters_isRejected() {
        QuoteRequRequestModel model = valid();
        model.setPhone("514-555-1234");

        assertThat(invalidFields(model)).containsOnlyKeys("phone");
    }

    @Test
    void tooLongText_isRejected() {
        QuoteRequRequestModel model = valid();
        model.setName("x".repeat(101));

        Map<String, String> errors = invalidFields(model);

        assertThat(errors).containsOnlyKeys("name");
        assertThat(errors.get("name")).isEqualTo("quoteRequest.name.tooLong");
    }

    @Test
    void privacyImportance_mustBeBetween1And5_whenSupplied() {
        QuoteRequRequestModel model = valid();
        model.setPrivacyImportance(0);

        assertThat(invalidFields(model)).containsOnlyKeys("privacyImportance");
    }
}
