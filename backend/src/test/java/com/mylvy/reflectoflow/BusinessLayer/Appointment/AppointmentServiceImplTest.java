package com.mylvy.reflectoflow.BusinessLayer.Appointment;

import com.mylvy.reflectoflow.BusinessLayer.Appointment.AppointmentService.Booking;
import com.mylvy.reflectoflow.BusinessLayer.Appointment.AppointmentService.Calendar;
import com.mylvy.reflectoflow.BusinessLayer.Appointment.AppointmentService.Dashboard;
import com.mylvy.reflectoflow.BusinessLayer.ClientQuoteService;
import com.mylvy.reflectoflow.BusinessLayer.ClientQuoteService.InstallationDetails;
import com.mylvy.reflectoflow.BusinessLayer.ProjectService;
import com.mylvy.reflectoflow.DataLayer.appointment.Appointment;
import com.mylvy.reflectoflow.DataLayer.appointment.AppointmentRepository;
import com.mylvy.reflectoflow.DataLayer.appointment.ClientInstallation;
import com.mylvy.reflectoflow.DataLayer.appointment.InstallationSlot;
import com.mylvy.reflectoflow.DataLayer.project.Project;
import com.mylvy.reflectoflow.DataLayer.project.ProjectStatus;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.SiteAddress;
import com.mylvy.reflectoflow.Exceptions.Exceptions.AppointmentUnavailableException;
import com.mylvy.reflectoflow.Exceptions.Exceptions.ClientQuoteException;
import io.r2dbc.spi.R2dbcDataIntegrityViolationException;
import io.r2dbc.spi.R2dbcTransientResourceException;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.TransientDataAccessResourceException;
import org.springframework.transaction.ReactiveTransaction;
import org.springframework.transaction.ReactiveTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionSystemException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import static com.mylvy.reflectoflow.DataLayer.appointment.AppointmentStatus.SCHEDULED;
import static com.mylvy.reflectoflow.DataLayer.appointment.AppointmentType.INSTALLATION;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AppointmentServiceImplTest {
    private static final String CLIENT = "user_client";
    private static final int QUOTE = 56;
    private static final int JOB = 12;
    private static final String ZONE = "America/Toronto";
    private static final LocalDate MONDAY = LocalDate.of(2027, 1, 4);
    private static final Instant MORNING = Instant.parse("2027-01-04T13:00:00Z");
    private static final Instant AFTERNOON = Instant.parse("2027-01-04T18:00:00Z");
    private static final Instant CLOSE = Instant.parse("2027-01-04T22:00:00Z");
    private static final Instant NINE = Instant.parse("2027-01-04T14:00:00Z");
    private static final Appointment SAVED = new Appointment(81, JOB, INSTALLATION, SCHEDULED, AFTERNOON, CLOSE);
    private static final SiteAddress ADDRESS = new SiteAddress("123 Rue Principale", "Chambly", "QC", "J3L 1A1");
    private static final BigDecimal HOURS = BigDecimal.valueOf(4);
    private static final InstallationDetails INSTALLATION_DETAILS = new InstallationDetails(ADDRESS, HOURS);
    private static final Booking BOOKING = new Booking(81, INSTALLATION, SCHEDULED, AFTERNOON, CLOSE, ADDRESS);

    @Mock ClientQuoteService quotes;
    @Mock ProjectService projects;
    @Mock AppointmentRepository appointments;
    @Mock ReactiveTransactionManager transactions;
    @Mock ReactiveTransaction transaction;
    private AppointmentService service;

    @BeforeEach
    void setUp() {
        // At exactly 8am in Toronto, the morning window is already closed to new bookings.
        service = new AppointmentServiceImpl(quotes, projects, appointments, transactions,
                Clock.fixed(MORNING, ZoneOffset.UTC), ZONE);
    }

    @Test
    void dashboardWithoutVerifiedEmailsDoesNotReadAnyAppointments() {
        when(quotes.verifiedEmails(CLIENT)).thenReturn(Mono.just(Set.of()));

        StepVerifier.create(service.dashboard(CLIENT))
                .expectNext(new Dashboard(ZONE, List.of(), List.of(), List.of())).verifyComplete();

        verifyNoInteractions(appointments);
    }

    @Test
    void dashboardKeepsOngoingVisitsVisibleAndShowsPastVisitsMostRecentFirst() {
        var emails = Set.of("client@example.org");
        var old = new ClientInstallation(1, "Main", "Montreal", MORNING.minusSeconds(90000), MORNING.minusSeconds(86400));
        var ended = new ClientInstallation(2, "Main", "Montreal", MORNING.minusSeconds(3600), MORNING);
        var current = new ClientInstallation(3, "Main", "Montreal", MORNING, MORNING.plusSeconds(3600));
        var next = new ClientInstallation(4, "Main", "Montreal", AFTERNOON, CLOSE);
        var open = new ClientInstallation(5, "Main", "Montreal", null, null);
        when(quotes.verifiedEmails(CLIENT)).thenReturn(Mono.just(emails));
        when(appointments.findClientInstallations(emails)).thenReturn(Flux.just(old, ended, current, next, open));

        StepVerifier.create(service.dashboard(CLIENT))
                .expectNext(new Dashboard(ZONE, List.of(current, next), List.of(open), List.of(ended, old)))
                .verifyComplete();
    }

    @Test
    void unacceptedQuoteBlocksTheCalendarAndBookingBeforeLookingUpJobs() {
        when(quotes.installationForAcceptedQuote(QUOTE, CLIENT)).thenReturn(Mono.empty());

        expectClosedCalendar();
        expectUnavailable(AFTERNOON);

        verifyNoInteractions(projects, appointments, transactions);
    }

    @Test
    void ownershipFailureIsPreservedWithoutRevealingAvailability() {
        var denied = new ClientQuoteException(ClientQuoteException.Reason.ACCESS_DENIED);
        when(quotes.installationForAcceptedQuote(QUOTE, CLIENT)).thenReturn(Mono.error(denied));

        StepVerifier.create(service.calendar(QUOTE, CLIENT, MONDAY)).verifyErrorMatches(error -> error == denied);
        StepVerifier.create(service.book(QUOTE, CLIENT, AFTERNOON)).verifyErrorMatches(error -> error == denied);

        verifyNoInteractions(projects, appointments, transactions);
    }

    @Test
    void acceptedQuoteWithoutAnInstallationJobCannotBeBooked() {
        when(quotes.installationForAcceptedQuote(QUOTE, CLIENT)).thenReturn(Mono.just(INSTALLATION_DETAILS));
        when(projects.findInstallationJob(QUOTE)).thenReturn(Mono.empty());

        expectClosedCalendar();
        expectUnavailable(AFTERNOON);

        verifyNoInteractions(appointments, transactions);
    }

    @Test
    void scheduledJobShowsTheExistingBookingAndPreventsASecondReservation() {
        approvedJob(ProjectStatus.SCHEDULED);
        when(appointments.findByProjectId(JOB)).thenReturn(Mono.just(SAVED));

        StepVerifier.create(service.calendar(QUOTE, CLIENT, null))
                .expectNext(new Calendar(MONDAY, ZONE, false, List.of(), BOOKING, null))
                .verifyComplete();
        expectUnavailable(AFTERNOON);

        verify(projects, never()).markScheduled(anyInt());
        verify(appointments, never()).save(any());
    }

    @Test
    void initialCalendarUsesTheBusinessDateEvenWhenUtcIsAlreadyTomorrow() {
        approvedJob(ProjectStatus.CREATED);
        var lateEvening = Clock.fixed(Instant.parse("2027-01-05T02:00:00Z"), ZoneOffset.UTC);
        var calendarService = new AppointmentServiceImpl(quotes, projects, appointments, transactions, lateEvening, ZONE);

        StepVerifier.create(calendarService.calendar(QUOTE, CLIENT, null))
                .expectNext(new Calendar(MONDAY, ZONE, true, List.of(), null, HOURS))
                .verifyComplete();

        verifyNoInteractions(appointments);
    }

    @Test
    void pastWeekdayHasNoSlotsAndCannotBeBooked() {
        approvedJob(ProjectStatus.CREATED);

        StepVerifier.create(service.calendar(QUOTE, CLIENT, MONDAY.minusWeeks(1)))
                .expectNext(new Calendar(MONDAY, ZONE, true, List.of(), null, HOURS))
                .verifyComplete();
        expectUnavailable(Instant.parse("2026-12-28T18:00:00Z"));

        verifyNoInteractions(appointments, transactions);
    }

    @Test
    void sameDayOffersOnlyFutureWindowsAndRejectsTheExactStartInstant() {
        approvedJob(ProjectStatus.CREATED);
        stubTransaction();
        when(appointments.findAllByStartsAtBeforeAndEndsAtAfter(CLOSE, MORNING)).thenReturn(Flux.empty());

        StepVerifier.create(service.calendar(QUOTE, CLIENT, MONDAY))
                .expectNextMatches(calendar -> calendar.slots().size() == 5
                        && calendar.slots().getFirst().equals(new InstallationSlot(NINE, AFTERNOON)))
                .verifyComplete();
        expectUnavailable(MORNING);
        expectUnavailable(AFTERNOON.plusSeconds(60));

        verify(projects, never()).markScheduled(anyInt());
        verify(appointments, never()).save(any());
    }

    @Test
    void nineOClockInstallationLeavesOnlyTheOneOClockStart() {
        approvedJob(ProjectStatus.CREATED);
        var taken = new Appointment(82, 99, INSTALLATION, SCHEDULED, NINE, AFTERNOON);
        when(appointments.findAllByStartsAtBeforeAndEndsAtAfter(CLOSE, MORNING)).thenReturn(Flux.just(taken));

        StepVerifier.create(service.calendar(QUOTE, CLIENT, MONDAY))
                .expectNext(new Calendar(MONDAY, ZONE, true, List.of(new InstallationSlot(AFTERNOON, CLOSE)), null, HOURS))
                .verifyComplete();
    }

    @Test
    void bookingRechecksAvailabilityAfterAnotherJobTakesTheWindow() {
        approvedJob(ProjectStatus.CREATED);
        stubTransaction();
        var taken = new Appointment(82, 99, INSTALLATION, SCHEDULED, AFTERNOON.minusSeconds(3600), CLOSE.minusSeconds(3600));
        when(appointments.findAllByStartsAtBeforeAndEndsAtAfter(CLOSE, MORNING))
                .thenReturn(Flux.empty()).thenReturn(Flux.just(taken));

        StepVerifier.create(service.calendar(QUOTE, CLIENT, MONDAY))
                .expectNextMatches(calendar -> calendar.slots().contains(new InstallationSlot(AFTERNOON, CLOSE)))
                .verifyComplete();
        expectUnavailable(AFTERNOON);

        verify(projects, never()).markScheduled(anyInt());
        verify(appointments, never()).save(any());
    }

    @Test
    void confirmsTheSelectedInstallationWithTheCorrectJobTypeStatusAndEndTime() {
        reservationAttempt(true);
        var expected = new Appointment(null, JOB, INSTALLATION, SCHEDULED, AFTERNOON, CLOSE);
        when(appointments.save(expected)).thenReturn(Mono.just(SAVED));

        StepVerifier.create(service.book(QUOTE, CLIENT, AFTERNOON)).expectNext(BOOKING).verifyComplete();

        verify(projects).markScheduled(JOB);
        verify(appointments).save(expected);
    }

    @Test
    void losingTheJobUpdatePreventsSavingAnAppointment() {
        reservationAttempt(false);

        expectUnavailable(AFTERNOON);

        verify(appointments, never()).save(any());
    }

    @Test
    void concurrentWindowClaimBecomesAnAvailabilityConflict() {
        reservationAttempt(true);
        when(appointments.save(any(Appointment.class))).thenReturn(Mono.error(new DuplicateKeyException("window")));

        expectUnavailable(AFTERNOON);
    }

    @Test
    void commitConflictRetriesTheBookingInANewTransaction() {
        reservationAttempt(true);
        when(appointments.save(any(Appointment.class))).thenReturn(Mono.just(SAVED));
        var conflict = new R2dbcTransientResourceException("Serialization failure", "40001");
        when(transactions.commit(transaction))
                .thenReturn(Mono.error(new TransactionSystemException("Commit failed", conflict)))
                .thenReturn(Mono.empty());

        StepVerifier.create(service.book(QUOTE, CLIENT, AFTERNOON)).expectNext(BOOKING).verifyComplete();

        verify(transactions, times(2)).getReactiveTransaction(any());
        verify(appointments, times(2)).findAllByStartsAtBeforeAndEndsAtAfter(CLOSE, MORNING);
    }

    @Test
    void afterDeadlockRechecksAvailabilityBeforeTryingToSaveAgain() {
        approvedJob(ProjectStatus.CREATED);
        stubTransaction();
        var taken = new Appointment(82, 99, INSTALLATION, SCHEDULED, AFTERNOON.minusSeconds(3600), CLOSE.minusSeconds(3600));
        when(appointments.findAllByStartsAtBeforeAndEndsAtAfter(CLOSE, MORNING))
                .thenReturn(Flux.empty()).thenReturn(Flux.just(taken));
        when(projects.markScheduled(JOB)).thenReturn(Mono.just(true));
        var deadlock = new R2dbcTransientResourceException("Deadlock", "40P01");
        when(appointments.save(any(Appointment.class)))
                .thenReturn(Mono.error(new TransientDataAccessResourceException("Rolled back", deadlock)));

        expectUnavailable(AFTERNOON);

        verify(projects).markScheduled(JOB);
        verify(appointments).save(any());
    }

    @Test
    void unexpectedSaveFailureIsNotReportedAsATakenWindow() {
        reservationAttempt(true);
        var failure = new DataIntegrityViolationException("Invalid project",
                new R2dbcDataIntegrityViolationException("Missing project", "23503"));
        when(appointments.save(any(Appointment.class))).thenReturn(Mono.error(failure));

        StepVerifier.create(service.book(QUOTE, CLIENT, AFTERNOON)).verifyErrorMatches(error -> error == failure);
    }

    private void approvedJob(ProjectStatus status) {
        when(quotes.installationForAcceptedQuote(QUOTE, CLIENT)).thenReturn(Mono.just(INSTALLATION_DETAILS));
        when(projects.findInstallationJob(QUOTE)).thenReturn(Mono.just(new Project(JOB, QUOTE, 23, status)));
    }

    private void reservationAttempt(boolean updated) {
        approvedJob(ProjectStatus.CREATED);
        stubTransaction();
        when(appointments.findAllByStartsAtBeforeAndEndsAtAfter(CLOSE, MORNING)).thenReturn(Flux.empty());
        when(projects.markScheduled(JOB)).thenReturn(Mono.just(updated));
    }

    private void stubTransaction() {
        when(transactions.getReactiveTransaction(argThat(definition ->
                definition.getIsolationLevel() == TransactionDefinition.ISOLATION_SERIALIZABLE)))
                .thenReturn(Mono.just(transaction));
        lenient().when(transactions.commit(transaction)).thenReturn(Mono.empty());
        lenient().when(transactions.rollback(transaction)).thenReturn(Mono.empty());
    }

    private void expectClosedCalendar() {
        StepVerifier.create(service.calendar(QUOTE, CLIENT, MONDAY))
                .expectNext(new Calendar(MONDAY, ZONE, false, List.of(), null, null))
                .verifyComplete();
    }

    private void expectUnavailable(Instant start) {
        StepVerifier.create(service.book(QUOTE, CLIENT, start)).verifyError(AppointmentUnavailableException.class);
    }
}
