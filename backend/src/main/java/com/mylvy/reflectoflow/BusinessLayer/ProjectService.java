package com.mylvy.reflectoflow.BusinessLayer;

import com.mylvy.reflectoflow.DataLayer.project.Project;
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

    Mono<ScheduledProjectResponse.Details> getScheduledProject(int projectId);

    Flux<ProjectSummaryResponseModel> getProjectsAwaitingScheduling();

    Mono<ProjectSummaryResponseModel> getProjectAwaitingScheduling(int projectId);

    Mono<QuoteBreakdownResponseDTO> getProjectQuote(int projectId);
}
