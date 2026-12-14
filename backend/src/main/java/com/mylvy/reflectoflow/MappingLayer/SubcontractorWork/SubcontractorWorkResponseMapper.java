package com.mylvy.reflectoflow.MappingLayer.SubcontractorWork;

import com.mylvy.reflectoflow.DataLayer.siteEvaluation.AssignedSiteEvaluation;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.ScheduledSiteEvaluation;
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
    @Mapping(target = "completedRecord", ignore = true)
    AssignedWorkResponseModel toAssignedWork(ScheduledSiteEvaluation siteEvaluation);

    @Mapping(target = "type", constant = "SITE_EVALUATION")
    AssignedWorkResponseModel toAssignedDetail(AssignedSiteEvaluation siteEvaluation,
                                               CompletedSiteEvaluationResponseModel completedRecord);

    CompletedSiteEvaluationResponseModel toCompletedRecord(AssignedSiteEvaluation siteEvaluation,
                                                          List<WindowMeasurement> windowMeasurements,
                                                          QuoteOutcomeResponseDTO quoteOutcome);

    @Mapping(target = "lengthUnit", constant = "cm")
    WindowMeasurementResponseModel toWindowMeasurement(WindowMeasurement measurement);

    NotificationResponseModel toNotification(SubcontractorNotificationView notification);
}
