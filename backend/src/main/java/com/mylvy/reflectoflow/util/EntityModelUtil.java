package com.mylvy.reflectoflow.util;

import java.util.Locale;
import org.mapstruct.Named;

public final class EntityModelUtil {
    private static final String OUTSIDE_WHITESPACE = "^[\\s\\p{Z}\\uFEFF]+|[\\s\\p{Z}\\uFEFF]+$";

    private EntityModelUtil() {
    }

    @Named("subcontractorStatus")
    public static String subcontractorStatus(boolean active) {
        return active ? "ACTIVE" : "INACTIVE";
    }

    @Named("trimContactText")
    public static String trimContactText(String value) {
        return value == null ? "" : value.replaceAll(OUTSIDE_WHITESPACE, "");
    }

    @Named("normalizeEmail")
    public static String normalizeEmail(String email) {
        return trimContactText(email).toLowerCase(Locale.ROOT);
    }

    @Named("normalizePhone")
    public static String normalizePhone(String phone) {
        return trimContactText(phone).replaceAll("[ ().-]", "");
    }
}
