package com.mylvy.reflectoflow.PresentationLayer.Subcontractor;

import com.mylvy.reflectoflow.DataLayer.Subcontractor.InvitationStatus;

public record SubcontractorResponseDTO(
        int id, String fullName, String email, String phone, String status, InvitationStatus invitationStatus,
        boolean accountLinked) {
}
