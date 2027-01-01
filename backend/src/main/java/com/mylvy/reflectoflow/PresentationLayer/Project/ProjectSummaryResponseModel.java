package com.mylvy.reflectoflow.PresentationLayer.Project;

import com.mylvy.reflectoflow.DataLayer.project.ProjectStatus;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.SiteAddress;

public record ProjectSummaryResponseModel(int projectId, String quoteReference,
                                          String clientName, SiteAddress serviceAddress, ProjectStatus status) implements ProjectDetailsResponse {
}
