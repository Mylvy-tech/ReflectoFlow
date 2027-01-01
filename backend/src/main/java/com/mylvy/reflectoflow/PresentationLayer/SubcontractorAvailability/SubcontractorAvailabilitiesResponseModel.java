package com.mylvy.reflectoflow.PresentationLayer.SubcontractorAvailability;

import java.util.List;

public record SubcontractorAvailabilitiesResponseModel(
        String timeZone, List<SubcontractorAvailabilityResponseModel> availabilities) {
}
