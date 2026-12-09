package com.mylvy.reflectoflow.DataLayer.Subcontractor;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

@Table("subcontractors")
public record Subcontractor(
        @Id Integer id,
        String fullName,
        String email,
        String phone,
        boolean active,
        String clerkUserId,
        InvitationStatus invitationStatus,
        String clerkInvitationId) {

    public Subcontractor asNewActiveRecord() {
        return new Subcontractor(null, fullName, email, phone, true, null, InvitationStatus.PENDING, null);
    }

    public Subcontractor withInvitation(InvitationStatus status, String invitationId) {
        return new Subcontractor(id, fullName, email, phone, active, clerkUserId, status, invitationId);
    }

    public Subcontractor withClerkUserId(String userId) {
        return new Subcontractor(id, fullName, email, phone, active, userId, invitationStatus, clerkInvitationId);
    }
}
