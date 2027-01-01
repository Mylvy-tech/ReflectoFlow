package com.mylvy.reflectoflow.BusinessLayer;

import com.mylvy.reflectoflow.DataLayer.project.Project;
import com.mylvy.reflectoflow.PresentationLayer.Project.ProjectDetailsResponse;
import com.mylvy.reflectoflow.PresentationLayer.Project.ProjectSummaryResponseModel;
import com.mylvy.reflectoflow.PresentationLayer.Project.ScheduledProjectResponse;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.QuoteBreakdownResponseDTO;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface ProjectService {
    Mono<Void> createInstallationJob(String quoteId, String quoteRequestId);

    Mono<Project> findInstallationJob(int quoteId);

    Mono<Boolean> markScheduled(int projectId);

    Flux<ScheduledProjectResponse> getScheduledProjects();

    Flux<ProjectSummaryResponseModel> getProjectsAwaitingScheduling();

    Mono<ProjectDetailsResponse> getProjectDetails(int projectId);

    Mono<QuoteBreakdownResponseDTO> getProjectQuote(int projectId);
}
