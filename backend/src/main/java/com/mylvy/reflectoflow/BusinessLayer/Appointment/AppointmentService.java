package com.mylvy.reflectoflow.BusinessLayer.Appointment;

import com.mylvy.reflectoflow.DataLayer.appointment.AppointmentStatus;
import com.mylvy.reflectoflow.DataLayer.appointment.AppointmentType;
import com.mylvy.reflectoflow.DataLayer.appointment.ClientInstallation;
import com.mylvy.reflectoflow.DataLayer.appointment.InstallationSlot;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.SiteAddress;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import reactor.core.publisher.Mono;

public interface AppointmentService {
    record Booking(int appointmentId, AppointmentType type, AppointmentStatus status,
                   Instant startsAt, Instant endsAt, SiteAddress serviceAddress) {}
    record Calendar(LocalDate today, String timeZone, boolean canSchedule,
                    List<InstallationSlot> slots, Booking booked, BigDecimal labourHours) {}
    record Dashboard(String timeZone, List<ClientInstallation> upcoming,
                     List<ClientInstallation> toSchedule, List<ClientInstallation> past) {}

    Mono<Dashboard> dashboard(String clientUserId);

    Mono<Calendar> calendar(int quoteId, String clientUserId, LocalDate date);
    Mono<Booking> book(int quoteId, String clientUserId, Instant startsAt);
}
