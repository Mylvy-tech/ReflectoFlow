package com.mylvy.reflectoflow.MappingLayer.SiteEvaluation;

import com.mylvy.reflectoflow.DataLayer.Subcontractor.Subcontractor;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequest;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.AssignedSiteEvaluation;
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

    @Mapping(target = ".", source = "assigned.evaluation")
    @Mapping(target = ".", source = "assigned.quoteRequest.serviceAddress")
    @Mapping(target = "id", source = "assigned.evaluation.id")
    @Mapping(target = "quoteRequestId", source = "assigned.quoteRequest.quoteRequestIdentifier.quoteRequestId")
    @Mapping(target = "clientName", source = "assigned.quoteRequest.name")
    @Mapping(target = "subcontractorName", source = "subcontractor.fullName")
    ScheduledSiteEvaluationResponseModel toScheduled(AssignedSiteEvaluation assigned, Subcontractor subcontractor);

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
