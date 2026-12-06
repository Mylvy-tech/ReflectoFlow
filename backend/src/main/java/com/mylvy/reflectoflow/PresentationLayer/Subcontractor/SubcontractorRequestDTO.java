package com.mylvy.reflectoflow.PresentationLayer.Subcontractor;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.Locale;

public record SubcontractorRequestDTO(
        @NotBlank(message = "subcontractor.fullName.required")
        @Size(max = 120, message = "subcontractor.fullName.tooLong")
        String fullName,
        @NotBlank(message = "subcontractor.email.invalid")
        @Size(max = 254, message = "subcontractor.email.invalid")
        @Pattern(regexp = EMAIL_PATTERN, message = "subcontractor.email.invalid")
        String email,
        @NotBlank(message = "subcontractor.phone.invalid")
        @Pattern(regexp = "[0-9]{10}", message = "subcontractor.phone.invalid")
        String phone) {
    private static final String EMAIL_ATOM = "[a-z0-9!#$%&'*+/=?^_{}|~\\x60-]+";
    private static final String DOMAIN_LABEL = "[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?";
    private static final String EMAIL_PATTERN =
            "(?=[^@]{1,64}@)" + EMAIL_ATOM + "(?:\\." + EMAIL_ATOM
                    + ")*@(?:" + DOMAIN_LABEL + "\\.)+" + DOMAIN_LABEL;
    private static final String OUTSIDE_WHITESPACE = "^[\\s\\p{Z}\\uFEFF]+|[\\s\\p{Z}\\uFEFF]+$";

    public SubcontractorRequestDTO {
        fullName = trim(fullName);
        email = trim(email).toLowerCase(Locale.ROOT);
        phone = trim(phone).replaceAll("[ ().-]", "");
    }

    private static String trim(String value) {
        return value == null ? "" : value.replaceAll(OUTSIDE_WHITESPACE, "");
    }
}
