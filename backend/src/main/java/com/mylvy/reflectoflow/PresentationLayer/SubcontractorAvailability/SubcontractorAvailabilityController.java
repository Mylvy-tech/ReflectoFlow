package com.mylvy.reflectoflow.PresentationLayer.SubcontractorAvailability;

import com.mylvy.reflectoflow.BusinessLayer.SubcontractorAvailabilityService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/subcontractors")
public class SubcontractorAvailabilityController {

    private final SubcontractorAvailabilityService availabilityService;

    public SubcontractorAvailabilityController(SubcontractorAvailabilityService availabilityService) {
        this.availabilityService = availabilityService;
    }

    @GetMapping(value = "/me/availabilities", produces = MediaType.APPLICATION_JSON_VALUE)
    public Mono<SubcontractorAvailabilitiesResponseModel> getMyAvailabilities(@AuthenticationPrincipal Jwt jwt) {
        return availabilityService.getMyAvailabilities(jwt.getSubject());
    }

    @PostMapping(value = "/me/availabilities", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public Mono<SubcontractorAvailabilityResponseModel> addAvailability(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody Mono<SubcontractorAvailabilityRequestModel> request) {
        return request.flatMap(body -> availabilityService.addAvailability(jwt.getSubject(), body));
    }

    @DeleteMapping("/me/availabilities/{availabilityId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public Mono<Void> removeAvailability(@AuthenticationPrincipal Jwt jwt, @PathVariable int availabilityId) {
        return availabilityService.removeAvailability(jwt.getSubject(), availabilityId);
    }

    @GetMapping(value = "/{subcontractorId}/availabilities", produces = MediaType.APPLICATION_JSON_VALUE)
    public Mono<SubcontractorAvailabilitiesResponseModel> getAvailabilities(@PathVariable int subcontractorId) {
        return availabilityService.getAvailabilities(subcontractorId);
    }
}
