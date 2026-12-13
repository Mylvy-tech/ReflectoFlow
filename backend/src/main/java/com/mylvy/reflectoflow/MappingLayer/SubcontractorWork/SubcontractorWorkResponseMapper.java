package com.mylvy.reflectoflow.MappingLayer.SubcontractorWork;

import com.mylvy.reflectoflow.DataLayer.siteEvaluation.ScheduledSiteEvaluation;
import com.mylvy.reflectoflow.DataLayer.subcontractorNotification.SubcontractorNotificationView;
import com.mylvy.reflectoflow.PresentationLayer.SubcontractorWork.AssignedWorkResponseModel;
import com.mylvy.reflectoflow.PresentationLayer.SubcontractorWork.NotificationResponseModel;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface SubcontractorWorkResponseMapper {
    @Mapping(target = "type", constant = "SITE_EVALUATION")
    AssignedWorkResponseModel toAssignedWork(ScheduledSiteEvaluation siteEvaluation);

    NotificationResponseModel toNotification(SubcontractorNotificationView notification);
}
