package com.mylvy.reflectoflow.PresentationLayer.Project;

public sealed interface ProjectDetailsResponse
        permits ProjectSummaryResponseModel, ScheduledProjectResponse.Details {}
