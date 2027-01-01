package com.mylvy.reflectoflow.BusinessLayer;

import com.mylvy.reflectoflow.PresentationLayer.SubcontractorAvailability.SubcontractorAvailabilitiesResponseModel;
import com.mylvy.reflectoflow.PresentationLayer.SubcontractorAvailability.SubcontractorAvailabilityRequestModel;
import com.mylvy.reflectoflow.PresentationLayer.SubcontractorAvailability.SubcontractorAvailabilityResponseModel;
import reactor.core.publisher.Mono;

public interface SubcontractorAvailabilityService {

    Mono<SubcontractorAvailabilitiesResponseModel> getMyAvailabilities(String clerkUserId);

    Mono<SubcontractorAvailabilityResponseModel> addAvailability(
            String clerkUserId, SubcontractorAvailabilityRequestModel request);

    Mono<Void> removeAvailability(String clerkUserId, int availabilityId);

    Mono<SubcontractorAvailabilitiesResponseModel> getAvailabilities(int subcontractorId);
}
