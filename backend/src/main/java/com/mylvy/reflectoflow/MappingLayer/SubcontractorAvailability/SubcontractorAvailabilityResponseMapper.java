package com.mylvy.reflectoflow.MappingLayer.SubcontractorAvailability;

import com.mylvy.reflectoflow.DataLayer.subcontractorAvailability.SubcontractorAvailability;
import com.mylvy.reflectoflow.PresentationLayer.SubcontractorAvailability.SubcontractorAvailabilityResponseModel;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface SubcontractorAvailabilityResponseMapper {

    SubcontractorAvailabilityResponseModel toResponse(SubcontractorAvailability availability);
}
