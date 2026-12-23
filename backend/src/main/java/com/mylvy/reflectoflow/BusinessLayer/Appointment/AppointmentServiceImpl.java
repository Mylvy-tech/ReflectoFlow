package com.mylvy.reflectoflow.BusinessLayer.Appointment;

import com.mylvy.reflectoflow.BusinessLayer.ClientQuoteService;
import com.mylvy.reflectoflow.BusinessLayer.ProjectService;
import com.mylvy.reflectoflow.DataLayer.appointment.Appointment;
import com.mylvy.reflectoflow.DataLayer.appointment.AppointmentRepository;
import com.mylvy.reflectoflow.DataLayer.appointment.ClientInstallation;
import com.mylvy.reflectoflow.DataLayer.appointment.InstallationSlot;
import com.mylvy.reflectoflow.DataLayer.project.Project;
import com.mylvy.reflectoflow.DataLayer.project.ProjectStatus;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.SiteAddress;
import com.mylvy.reflectoflow.Exceptions.Exceptions.AppointmentUnavailableException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.reactive.TransactionalOperator;
import reactor.core.publisher.Mono;

@Service
public class AppointmentServiceImpl implements AppointmentService {
    private final ClientQuoteService quotes;
    private final ProjectService projects;
    private final AppointmentRepository appointments;
    private final TransactionalOperator transactions;
    private final Clock clock;

    public AppointmentServiceImpl(ClientQuoteService quotes, ProjectService projects,
                                  AppointmentRepository appointments, TransactionalOperator transactions,
                                  Clock clock, @Value("${app.time-zone}") String zone) {
        this.quotes = quotes;
        this.projects = projects;
        this.appointments = appointments;
        this.transactions = transactions;
        this.clock = clock.withZone(ZoneId.of(zone));
    }

    @Override
    public Mono<Dashboard> dashboard(String clientUserId) {
        return quotes.verifiedEmails(clientUserId)
                .filter(emails -> !emails.isEmpty())
                .flatMapMany(appointments::findClientInstallations)
                .collectList()
                .map(this::groupInstallations);
    }

    private Dashboard groupInstallations(List<ClientInstallation> installations) {
        var upcoming = new ArrayList<ClientInstallation>();
        var toSchedule = new ArrayList<ClientInstallation>();
        var past = new ArrayList<ClientInstallation>();
        Instant now = clock.instant();
        for (ClientInstallation visit : installations) {
            if (visit.startsAt() == null) toSchedule.add(visit);
            else if (visit.endsAt().isAfter(now)) upcoming.add(visit);
            else past.add(visit);
        }
        return new Dashboard(clock.getZone().getId(), upcoming, toSchedule, past.reversed());
    }

    private record ApprovedJob(Project project, SiteAddress address) {
        Booking booking(Appointment saved) {
            return new Booking(saved.id(), saved.appointmentType(), saved.status(),
                    saved.startsAt(), saved.endsAt(), address);
        }
    }

    private Mono<ApprovedJob> approvedJob(int quoteId, String clientUserId) {
        return quotes.installationAddressForAcceptedQuote(quoteId, clientUserId)
                .flatMap(address -> projects.findInstallationJob(quoteId)
                        .map(project -> new ApprovedJob(project, address)));
    }

    @Override
    public Mono<Calendar> calendar(int quoteId, String clientUserId, LocalDate date) {
        LocalDate today = LocalDate.now(clock);
        String zone = clock.getZone().getId();
        return approvedJob(quoteId, clientUserId).flatMap(job -> {
            if (job.project().status() == ProjectStatus.CREATED) {
                return available(date).map(slots -> new Calendar(today, zone, true, slots, null));
            }
            return appointments.findByProjectId(job.project().id())
                    .map(saved -> new Calendar(today, zone, false, List.of(), job.booking(saved)));
        }).defaultIfEmpty(new Calendar(today, zone, false, List.of(), null));
    }

    private Mono<List<InstallationSlot>> available(LocalDate date) {
        if (date == null || date.isBefore(LocalDate.now(clock))) return Mono.just(List.of());
        var slots = InstallationSlot.forDay(date, clock.getZone());
        if (slots.isEmpty()) return Mono.just(List.of());
        return appointments.findAllByStartsAtIn(slots.stream().map(InstallationSlot::startsAt).toList())
                .map(Appointment::startsAt).collectList()
                .map(taken -> slots.stream()
                        .filter(slot -> slot.startsAt().isAfter(clock.instant()) && !taken.contains(slot.startsAt()))
                        .toList());
    }

    @Override
    public Mono<Booking> book(int quoteId, String clientUserId, Instant startsAt) {
        LocalDate date = startsAt.atZone(clock.getZone()).toLocalDate();
        return approvedJob(quoteId, clientUserId)
                .filter(job -> job.project().status() == ProjectStatus.CREATED)
                .flatMap(job -> available(date)
                        .flatMapIterable(slots -> slots)
                        .filter(slot -> slot.startsAt().equals(startsAt)).next()
                        .flatMap(slot -> reserve(job.project().id(), slot))
                        .map(job::booking))
                .switchIfEmpty(Mono.error(AppointmentUnavailableException::new));
    }

    private Mono<Appointment> reserve(int projectId, InstallationSlot slot) {
        // A lost race for the window must also roll back the job's status change.
        return projects.markScheduled(projectId)
                .filter(updated -> updated && slot.startsAt().isAfter(clock.instant()))
                .switchIfEmpty(Mono.error(AppointmentUnavailableException::new))
                .flatMap(updated -> appointments.save(Appointment.scheduleInstallation(projectId, slot)))
                .as(transactions::transactional)
                .onErrorMap(DuplicateKeyException.class, error -> new AppointmentUnavailableException());
    }

}
