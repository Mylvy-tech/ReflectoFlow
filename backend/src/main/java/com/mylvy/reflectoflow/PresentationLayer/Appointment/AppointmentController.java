package com.mylvy.reflectoflow.PresentationLayer.Appointment;

import com.mylvy.reflectoflow.BusinessLayer.Appointment.AppointmentService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/client")
@PreAuthorize("hasRole('CLIENT')")
@RequiredArgsConstructor
public class AppointmentController {
    private final AppointmentService appointments;

    public record Selection(@NotNull Instant startsAt) {}

    @GetMapping("/appointments")
    public Mono<AppointmentService.Dashboard> dashboard(@AuthenticationPrincipal Jwt jwt) {
        return appointments.dashboard(jwt.getSubject());
    }

    @GetMapping("/quotes/{quoteId}/installation")
    public Mono<AppointmentService.Calendar> calendar(@PathVariable int quoteId, @AuthenticationPrincipal Jwt jwt,
                                                      @RequestParam(required = false) LocalDate date) {
        return appointments.calendar(quoteId, jwt.getSubject(), date);
    }

    @PostMapping("/quotes/{quoteId}/installation")
    @ResponseStatus(HttpStatus.CREATED)
    public Mono<AppointmentService.Booking> book(@PathVariable int quoteId, @AuthenticationPrincipal Jwt jwt,
                                                 @Valid @RequestBody Selection selection) {
        return appointments.book(quoteId, jwt.getSubject(), selection.startsAt());
    }
}
