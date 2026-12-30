package com.mylvy.reflectoflow.BusinessLayer.Appointment;

import com.mylvy.reflectoflow.BusinessLayer.ClientQuoteService;
import com.mylvy.reflectoflow.BusinessLayer.ClientQuoteService.InstallationDetails;
import com.mylvy.reflectoflow.BusinessLayer.ProjectService;
import com.mylvy.reflectoflow.DataLayer.appointment.Appointment;
import com.mylvy.reflectoflow.DataLayer.appointment.AppointmentRepository;
import com.mylvy.reflectoflow.DataLayer.appointment.ClientInstallation;
import com.mylvy.reflectoflow.DataLayer.appointment.InstallationSlot;
import com.mylvy.reflectoflow.DataLayer.project.Project;
import com.mylvy.reflectoflow.DataLayer.project.ProjectStatus;
import com.mylvy.reflectoflow.Exceptions.Exceptions.AppointmentUnavailableException;
import io.r2dbc.spi.R2dbcException;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.ReactiveTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.reactive.TransactionalOperator;
import org.springframework.transaction.support.DefaultTransactionDefinition;
import reactor.core.publisher.Mono;
import reactor.util.retry.Retry;

@Service
public class AppointmentServiceImpl implements AppointmentService {
    private final ClientQuoteService quotes;
    private final ProjectService projects;
    private final AppointmentRepository appointments;
    private final TransactionalOperator bookingTransaction;
    private final Clock clock;

    public AppointmentServiceImpl(ClientQuoteService quotes, ProjectService projects,
                                  AppointmentRepository appointments, ReactiveTransactionManager transactions,
                                  Clock clock, @Value("${app.time-zone}") String zone) {
        this.quotes = quotes;
        this.projects = projects;
        this.appointments = appointments;
        // Protect the overlap check even when there are no existing appointments to lock.
        var definition = new DefaultTransactionDefinition();
        definition.setIsolationLevel(TransactionDefinition.ISOLATION_SERIALIZABLE);
        this.bookingTransaction = TransactionalOperator.create(transactions, definition);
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

    private record ApprovedJob(Project project, InstallationDetails installation) {
        Booking booking(Appointment saved) {
            return new Booking(saved.id(), saved.appointmentType(), saved.status(),
                    saved.startsAt(), saved.endsAt(), installation.address());
        }
    }

    private Mono<ApprovedJob> approvedJob(int quoteId, String clientUserId) {
        return quotes.installationForAcceptedQuote(quoteId, clientUserId)
                .flatMap(installation -> projects.findInstallationJob(quoteId)
                        .map(project -> new ApprovedJob(project, installation)));
    }

    @Override
    public Mono<Calendar> calendar(int quoteId, String clientUserId, LocalDate date) {
        LocalDate today = LocalDate.now(clock);
        String zone = clock.getZone().getId();
        return approvedJob(quoteId, clientUserId).flatMap(job -> {
            if (job.project().status() == ProjectStatus.CREATED) {
                BigDecimal hours = job.installation().labourHours();
                return available(date, hours).map(slots ->
                        new Calendar(today, zone, InstallationSlot.fitsWorkday(hours), slots, null, hours));
            }
            return appointments.findByProjectId(job.project().id())
                    .map(saved -> new Calendar(today, zone, false, List.of(), job.booking(saved), null));
        }).defaultIfEmpty(new Calendar(today, zone, false, List.of(), null, null));
    }

    private Mono<List<InstallationSlot>> available(LocalDate date, BigDecimal hours) {
        if (date == null || date.isBefore(LocalDate.now(clock))) return Mono.just(List.of());
        var slots = InstallationSlot.forDay(date, clock.getZone(), hours);
        if (slots.isEmpty()) return Mono.just(List.of());
        return appointments.findAllByStartsAtBeforeAndEndsAtAfter(slots.getLast().endsAt(), slots.getFirst().startsAt())
                .collectList()
                .map(taken -> slots.stream()
                        .filter(slot -> slot.startsAt().isAfter(clock.instant()))
                        .filter(slot -> taken.stream().noneMatch(slot::overlaps))
                        .toList());
    }

    @Override
    public Mono<Booking> book(int quoteId, String clientUserId, Instant startsAt) {
        return approvedJob(quoteId, clientUserId)
                .filter(job -> job.project().status() == ProjectStatus.CREATED && startsAt.isAfter(clock.instant()))
                .flatMap(job -> reserve(job, startsAt).map(job::booking))
                .switchIfEmpty(Mono.error(AppointmentUnavailableException::new));
    }

    private Mono<Appointment> reserve(ApprovedJob job, Instant startsAt) {
        int projectId = job.project().id();
        LocalDate date = startsAt.atZone(clock.getZone()).toLocalDate();
        return Mono.defer(() -> available(date, job.installation().labourHours()))
                .flatMapIterable(slots -> slots)
                .filter(slot -> slot.startsAt().equals(startsAt)).next()
                .flatMap(slot -> projects.markScheduled(projectId)
                        .filter(updated -> updated && startsAt.isAfter(clock.instant()))
                        .switchIfEmpty(Mono.error(AppointmentUnavailableException::new))
                        .flatMap(updated -> appointments.save(Appointment.scheduleInstallation(projectId, slot))))
                .as(bookingTransaction::transactional)
                // A serialization failure can happen at commit. Retry the whole availability check.
                .retryWhen(Retry.max(3).filter(AppointmentServiceImpl::canRetryBooking)
                        .onRetryExhaustedThrow((spec, signal) -> signal.failure()))
                .onErrorMap(DuplicateKeyException.class, error -> new AppointmentUnavailableException());
    }

    private static boolean canRetryBooking(Throwable failure) {
        return NestedExceptionUtils.getMostSpecificCause(failure) instanceof R2dbcException cause
                && ("40001".equals(cause.getSqlState()) || "40P01".equals(cause.getSqlState()));
    }
}
