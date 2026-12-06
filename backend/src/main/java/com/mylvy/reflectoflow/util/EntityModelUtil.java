package com.mylvy.reflectoflow.util;

import org.mapstruct.Named;

public final class EntityModelUtil {
    private EntityModelUtil() {
    }

    @Named("subcontractorStatus")
    public static String subcontractorStatus(boolean active) {
        return active ? "ACTIVE" : "INACTIVE";
    }
}
