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
            // US-28: filled by TrackingProgressService, from the evaluation and the quote
            @Mapping(target = "step", ignore = true),
            @Mapping(target = "lastChangedAt", ignore = true),
            @Mapping(target = "evaluationStartsAt", ignore = true),
            @Mapping(target = "evaluationEndsAt", ignore = true),
            @Mapping(target = "quote", ignore = true),
    })
    TrackingResponseModel toResponseModel(QuoteRequest quoteRequest);
}
