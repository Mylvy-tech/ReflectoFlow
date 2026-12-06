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

    public static Subcontractor active(String name, String email, String phone) {
        return new Subcontractor(null, name, email, phone, true, null, InvitationStatus.PENDING, null);
    }

    public Subcontractor withInvitation(InvitationStatus status, String invitationId) {
        return new Subcontractor(id, fullName, email, phone, active, clerkUserId, status, invitationId);
    }
}
