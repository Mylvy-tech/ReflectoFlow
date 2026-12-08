package com.mylvy.reflectoflow.PresentationLayer.Subcontractor;

import com.mylvy.reflectoflow.util.EntityModelUtil;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;

@Getter
public class SubcontractorRequestDTO {
    private static final String INVALID_EMAIL = "subcontractor.email.invalid";
    private static final String INVALID_PHONE = "subcontractor.phone.invalid";
    private static final String EMAIL_WITH_DOTTED_DOMAIN =
            "[a-z0-9.!#$%&'*+/=?^_{}|~\\x60-]+@[a-z0-9.-]+\\.[a-z0-9-]+";

    @NotBlank(message = "subcontractor.fullName.required")
    @Size(max = 120, message = "subcontractor.fullName.tooLong")
    private String fullName;

    @NotBlank(message = INVALID_EMAIL)
    @Size(max = 254, message = INVALID_EMAIL)
    @Email(regexp = EMAIL_WITH_DOTTED_DOMAIN, message = INVALID_EMAIL)
    private String email;

    @NotBlank(message = INVALID_PHONE)
    @Pattern(regexp = "[0-9]{10}", message = INVALID_PHONE)
    private String phone;

    public void setFullName(String fullName) {
        this.fullName = EntityModelUtil.trimContactText(fullName);
    }

    public void setEmail(String email) {
        this.email = EntityModelUtil.normalizeEmail(email);
    }

    public void setPhone(String phone) {
        this.phone = EntityModelUtil.normalizePhone(phone);
    }
}
