package com.mylvy.reflectoflow.MappingLayer.SiteEvaluation;

import com.mylvy.reflectoflow.DataLayer.Subcontractor.Subcontractor;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequest;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.ScheduledSiteEvaluation;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.SiteEvaluation;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.AssignableSubcontractorResponseModel;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.ScheduledSiteEvaluationResponseModel;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.SiteEvaluationResponseModel;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Mappings;

@Mapper(componentModel = "spring")
public interface SiteEvaluationResponseMapper {
    AssignableSubcontractorResponseModel toAssignableSubcontractor(Subcontractor subcontractor);

    ScheduledSiteEvaluationResponseModel toScheduled(ScheduledSiteEvaluation siteEvaluation);

    @Mappings({
            @Mapping(source = "quoteRequest.quoteRequestIdentifier.quoteRequestId", target = "quoteRequestId"),
            @Mapping(source = "quoteRequest.status", target = "quoteRequestStatus"),
            @Mapping(source = "subcontractor.id", target = "subcontractorId"),
            @Mapping(source = "subcontractor.fullName", target = "subcontractorName"),
            @Mapping(source = "siteEvaluation.startsAt", target = "startsAt"),
            @Mapping(source = "siteEvaluation.endsAt", target = "endsAt"),
    })
    SiteEvaluationResponseModel toResponse(
            QuoteRequest quoteRequest, Subcontractor subcontractor, SiteEvaluation siteEvaluation);
}
