package com.mylvy.reflectoflow.util;

import com.mylvy.reflectoflow.DataLayer.Subcontractor.Subcontractor;
import com.mylvy.reflectoflow.PresentationLayer.Subcontractor.SubcontractorResponseDTO;

public final class EntityModelUtil {
    private EntityModelUtil() {
    }

    public static SubcontractorResponseDTO toSubcontractorResponse(Subcontractor subcontractor) {
        return new SubcontractorResponseDTO(
                subcontractor.id(), subcontractor.fullName(), subcontractor.email(), subcontractor.phone(),
                subcontractor.active() ? "ACTIVE" : "INACTIVE", subcontractor.invitationStatus());
    }
}
