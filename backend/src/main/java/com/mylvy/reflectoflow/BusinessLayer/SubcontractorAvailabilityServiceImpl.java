package com.mylvy.reflectoflow.BusinessLayer;

import com.mylvy.reflectoflow.DataLayer.subcontractorAvailability.SubcontractorAvailability;
import com.mylvy.reflectoflow.DataLayer.subcontractorAvailability.SubcontractorAvailabilityRepository;
import com.mylvy.reflectoflow.Exceptions.Exceptions.RequestValidationException;
import com.mylvy.reflectoflow.Exceptions.Exceptions.ResourceNotFoundException;
import com.mylvy.reflectoflow.MappingLayer.SubcontractorAvailability.SubcontractorAvailabilityResponseMapper;
import com.mylvy.reflectoflow.PresentationLayer.SubcontractorAvailability.SubcontractorAvailabilitiesResponseModel;
import com.mylvy.reflectoflow.PresentationLayer.SubcontractorAvailability.SubcontractorAvailabilityRequestModel;
import com.mylvy.reflectoflow.PresentationLayer.SubcontractorAvailability.SubcontractorAvailabilityResponseModel;
import com.mylvy.reflectoflow.configuration.BusinessDay;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

@Service
public class SubcontractorAvailabilityServiceImpl implements SubcontractorAvailabilityService {

    private static final String DATE_FIELD = "date";
    private static final String START_TIME_FIELD = "startTime";
    private static final String END_TIME_FIELD = "endTime";
    private static final String DATE_IN_THE_PAST = "availability.date.past";
    private static final String START_TIME_IN_THE_PAST = "availability.startTime.past";
    private static final String END_TIME_NOT_AFTER_START = "availability.endTime.beforeStart";

    private final SubcontractorService subcontractorService;
    private final SubcontractorAvailabilityRepository availabilities;
    private final SubcontractorAvailabilityResponseMapper responseMapper;
    private final BusinessDay businessDay;

    public SubcontractorAvailabilityServiceImpl(
            SubcontractorService subcontractorService,
            SubcontractorAvailabilityRepository availabilities,
            SubcontractorAvailabilityResponseMapper responseMapper,
            BusinessDay businessDay) {
        this.subcontractorService = subcontractorService;
        this.availabilities = availabilities;
        this.responseMapper = responseMapper;
        this.businessDay = businessDay;
    }

    @Override
    public Mono<SubcontractorAvailabilitiesResponseModel> getMyAvailabilities(String clerkUserId) {
        return subcontractorService.getActiveLinkedSubcontractor(clerkUserId)
                .flatMap(subcontractor -> findUpcoming(subcontractor.id()));
    }

    @Override
    public Mono<SubcontractorAvailabilityResponseModel> addAvailability(
            String clerkUserId, SubcontractorAvailabilityRequestModel request) {
        Map<String, String> errors = findErrors(request);
        if (!errors.isEmpty()) {
            return Mono.error(new RequestValidationException(errors));
        }

        Instant startsAt = businessDay.at(request.getDate(), request.getStartTime());
        Instant endsAt = businessDay.at(request.getDate(), request.getEndTime());
        return subcontractorService.getActiveLinkedSubcontractor(clerkUserId)
                .flatMap(subcontractor -> availabilities.save(
                        new SubcontractorAvailability(null, subcontractor.id(), startsAt, endsAt)))
                .map(responseMapper::toResponse);
    }

    @Override
    public Mono<Void> removeAvailability(String clerkUserId, int availabilityId) {
        return subcontractorService.getActiveLinkedSubcontractor(clerkUserId)
                .flatMap(subcontractor -> availabilities.findByIdAndSubcontractorId(
                        availabilityId, subcontractor.id()))
                .switchIfEmpty(Mono.error(() -> new ResourceNotFoundException(
                        "Availability not found: " + availabilityId)))
                .flatMap(availabilities::delete);
    }

    @Override
    public Mono<SubcontractorAvailabilitiesResponseModel> getAvailabilities(int subcontractorId) {
        return subcontractorService.getSubcontractor(subcontractorId)
                .flatMap(subcontractor -> findUpcoming(subcontractor.id()));
    }

    private Mono<SubcontractorAvailabilitiesResponseModel> findUpcoming(int subcontractorId) {
        return availabilities
                .findAllBySubcontractorIdAndEndsAtAfterOrderByStartsAtAscIdAsc(subcontractorId, businessDay.now())
                .map(responseMapper::toResponse)
                .collectList()
                .map(upcoming -> new SubcontractorAvailabilitiesResponseModel(businessDay.timeZone(), upcoming));
    }

    private Map<String, String> findErrors(SubcontractorAvailabilityRequestModel request) {
        Map<String, String> errors = new LinkedHashMap<>();
        if (request.getDate().isBefore(businessDay.today())) {
            errors.put(DATE_FIELD, DATE_IN_THE_PAST);
        } else if (!businessDay.at(request.getDate(), request.getStartTime()).isAfter(businessDay.now())) {
            errors.put(START_TIME_FIELD, START_TIME_IN_THE_PAST);
        }
        if (!request.getEndTime().isAfter(request.getStartTime())) {
            errors.put(END_TIME_FIELD, END_TIME_NOT_AFTER_START);
        }
        return errors;
    }
}
