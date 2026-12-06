package com.mylvy.reflectoflow.PresentationLayer.Subcontractor;

import com.mylvy.reflectoflow.util.EntityModelUtil;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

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
    public SubcontractorRequestDTO {
        fullName = EntityModelUtil.trimContactText(fullName);
        email = EntityModelUtil.normalizeEmail(email);
        phone = EntityModelUtil.trimContactText(phone).replaceAll("[ ().-]", "");
    }
}
