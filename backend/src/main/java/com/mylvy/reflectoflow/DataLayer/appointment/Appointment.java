package com.mylvy.reflectoflow.DataLayer.appointment;

import java.time.Instant;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

@Table("appointments")
public record Appointment(@Id Integer id, int projectId, AppointmentType appointmentType,
                          AppointmentStatus status, Instant startsAt, Instant endsAt) {
    public static Appointment scheduleInstallation(int projectId, InstallationSlot slot) {
        return new Appointment(null, projectId, AppointmentType.INSTALLATION, AppointmentStatus.SCHEDULED,
                slot.startsAt(), slot.endsAt());
    }
}
