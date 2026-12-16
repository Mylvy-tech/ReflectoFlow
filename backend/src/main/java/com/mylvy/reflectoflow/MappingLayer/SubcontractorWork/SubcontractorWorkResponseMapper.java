package com.mylvy.reflectoflow.MappingLayer.SubcontractorWork;

import com.mylvy.reflectoflow.DataLayer.siteEvaluation.ScheduledSiteEvaluation;
import com.mylvy.reflectoflow.DataLayer.subcontractorNotification.SubcontractorNotificationView;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.CompletedSiteEvaluationResponseModel;
import com.mylvy.reflectoflow.PresentationLayer.SubcontractorWork.AssignedWorkResponseModel;
import com.mylvy.reflectoflow.PresentationLayer.SubcontractorWork.NotificationResponseModel;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface SubcontractorWorkResponseMapper {

    @Mapping(target = "type", constant = "SITE_EVALUATION")
    @Mapping(target = "completedRecord", ignore = true)
    AssignedWorkResponseModel toAssignedWork(ScheduledSiteEvaluation siteEvaluation);

    @Mapping(target = "type", constant = "SITE_EVALUATION")
    @Mapping(target = "completedRecord", source = "completedRecord")
    AssignedWorkResponseModel toAssignedWork(
            ScheduledSiteEvaluation siteEvaluation,
            CompletedSiteEvaluationResponseModel completedRecord
    );

    NotificationResponseModel toNotification(SubcontractorNotificationView notification);
}