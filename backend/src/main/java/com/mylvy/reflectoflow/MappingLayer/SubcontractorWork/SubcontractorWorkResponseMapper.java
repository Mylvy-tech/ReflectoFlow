
package com.mylvy.reflectoflow.MappingLayer.SubcontractorWork;

import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.QuoteOutcomeStatus;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.AssignedSiteEvaluation;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.SiteEvaluation;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.WindowMeasurement;
import com.mylvy.reflectoflow.DataLayer.subcontractorNotification.SubcontractorNotificationView;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.QuoteOutcomeResponseDTO;
import com.mylvy.reflectoflow.PresentationLayer.SubcontractorWork.AssignedWorkResponseModel;
import com.mylvy.reflectoflow.PresentationLayer.SubcontractorWork.CompletedSiteEvaluationResponseModel;
import com.mylvy.reflectoflow.PresentationLayer.SubcontractorWork.NotificationResponseModel;
import com.mylvy.reflectoflow.PresentationLayer.SubcontractorWork.WindowMeasurementResponseModel;

import java.util.List;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface SubcontractorWorkResponseMapper {

    @Mapping(target = "type", constant = "SITE_EVALUATION")
    @Mapping(target = ".", source = "assigned.evaluation")
    @Mapping(target = ".", source = "assigned.quoteRequest.serviceAddress")
    @Mapping(target = "quoteRequestId",
            source = "assigned.quoteRequest.quoteRequestIdentifier.quoteRequestId")
    @Mapping(target = "clientName", source = "assigned.quoteRequest.name")
    @Mapping(target = "clientPhone", source = "assigned.quoteRequest.phone")
    AssignedWorkResponseModel toAssignedWork(
            AssignedSiteEvaluation assigned,
            CompletedSiteEvaluationResponseModel completedRecord,
            QuoteOutcomeStatus quoteStatus);

    default AssignedWorkResponseModel toAssignedWork(
            AssignedSiteEvaluation assigned, CompletedSiteEvaluationResponseModel record) {
        return toAssignedWork(assigned, record, null);
    }

    CompletedSiteEvaluationResponseModel toCompletedRecord(
            SiteEvaluation siteEvaluation,
            List<WindowMeasurement> windowMeasurements,
            QuoteOutcomeResponseDTO quoteOutcome);

    @Mapping(target = "lengthUnit", constant = "cm")
    WindowMeasurementResponseModel toWindowMeasurement(WindowMeasurement measurement);

    NotificationResponseModel toNotification(
            SubcontractorNotificationView notification);
}
