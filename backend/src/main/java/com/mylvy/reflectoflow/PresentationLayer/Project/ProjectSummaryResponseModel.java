package com.mylvy.reflectoflow.PresentationLayer.Project;

import com.mylvy.reflectoflow.DataLayer.project.ProjectStatus;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.SiteAddress;
import java.util.UUID;

public record ProjectSummaryResponseModel(UUID projectId, String projectReference, String quoteReference,
                                          String clientName, SiteAddress serviceAddress, ProjectStatus status) {
}
