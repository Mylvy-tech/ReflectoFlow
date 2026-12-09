package com.mylvy.reflectoflow.MappingLayer.Tracking;

import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequest;
import com.mylvy.reflectoflow.PresentationLayer.Tracking.TrackingResponseModel;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Mappings;

@Mapper(componentModel = "spring")
public interface TrackingResponseMapper {
    @Mappings({
            @Mapping(source = "quoteRequestIdentifier.quoteRequestId", target = "quoteRequestId"),
            @Mapping(source = "requestedAt", target = "requestedAt"),
            @Mapping(source = "status", target = "status"),
            @Mapping(source = "requestedProjectType", target = "projectType"),
    })
    TrackingResponseModel toResponseModel(QuoteRequest quoteRequest);
}
