package com.mylvy.reflectoflow.BusinessLayer;

import com.mylvy.reflectoflow.DataLayer.project.Project;
import com.mylvy.reflectoflow.DataLayer.project.ProjectRepository;
import com.mylvy.reflectoflow.DataLayer.project.ProjectRepository.FilmWindows;
import com.mylvy.reflectoflow.DataLayer.project.ProjectStatus;
import com.mylvy.reflectoflow.DataLayer.project.ScheduledProject;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequest;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.SiteAddress;
import com.mylvy.reflectoflow.Exceptions.Exceptions.ResourceNotFoundException;
import com.mylvy.reflectoflow.PresentationLayer.Project.ProjectSummaryResponseModel;
import com.mylvy.reflectoflow.PresentationLayer.Project.ScheduledProjectResponse;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.QuoteBreakdownResponseDTO;
import java.time.ZoneId;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Service
public class ProjectServiceImpl implements ProjectService {
    private final ProjectRepository projects;
    private final QuoteService quotes;
    private final QuoteRequestService quoteRequests;
    private final ZoneId timeZone;

    // RFS-19 calls ProjectService from QuoteService during approval.
    public ProjectServiceImpl(ProjectRepository projects, @Lazy QuoteService quotes, QuoteRequestService quoteRequests,
                              @Value("${app.time-zone}") ZoneId timeZone) {
        this.timeZone = timeZone;
        this.projects = projects;
        this.quotes = quotes;
        this.quoteRequests = quoteRequests;
    }

    @Override
    public Mono<Void> createInstallationJob(String quoteId, String quoteRequestId) {
        return quotes.findProjectLink(quoteId)
                .flatMap(link -> quoteRequests.findQuoteRequest(link.quoteRequestId())
                        .filter(request -> request.getQuoteRequestIdentifier().getQuoteRequestId().equals(quoteRequestId))
                        .map(request -> Project.awaitingScheduling(link.quoteId(), request.getId())))
                .switchIfEmpty(Mono.error(() -> new IllegalArgumentException("Quote and Quote Request do not match")))
                .flatMap(projects::save)
                .then();
    }

    @Override
    public Mono<Project> findInstallationJob(int quoteId) {
        return projects.findByQuoteId(quoteId);
    }

    @Override
    @Transactional
    public Mono<Boolean> markScheduled(int projectId) {
        return projects.findForUpdateByIdAndStatus(projectId, ProjectStatus.CREATED)
                .map(Project::scheduled)
                .flatMap(projects::save)
                .hasElement();
    }

    @Override
    public Flux<ScheduledProjectResponse> getScheduledProjects() {
        return projects.findScheduledProjects().map(this::scheduledSummary);
    }

    @Override
    public Mono<ScheduledProjectResponse.Details> getScheduledProject(int projectId) {
        return projects.findScheduledProject(projectId)
                .switchIfEmpty(Mono.error(() -> new ResourceNotFoundException("Project not found: " + projectId)))
                .flatMap(project -> projects.findWindowsByFilm(project.quoteId()).collectList()
                        .map(films -> new ScheduledProjectResponse.Details(scheduledSummary(project),
                                films.stream().mapToLong(FilmWindows::windowCount).sum(),
                                films.stream().map(FilmWindows::filmType).toList())));
    }

    private ScheduledProjectResponse scheduledSummary(ScheduledProject project) {
        var address = new SiteAddress(project.street(), project.city(), project.province(), project.postalCode());
        return new ScheduledProjectResponse(project.projectId(), project.clientName(), address,
                ProjectStatus.SCHEDULED, project.startsAt().atZone(timeZone).toLocalDate(),
                project.startsAt(), project.endsAt(), timeZone.getId());
    }

    @Override
    public Flux<ProjectSummaryResponseModel> getProjectsAwaitingScheduling() {
        return projects.findAllByStatusOrderByIdDesc(ProjectStatus.CREATED)
                .collectList()
                .filter(list -> !list.isEmpty())
                .flatMapMany(list -> {
                    var requestIds = list.stream().map(Project::quoteRequestId).distinct().toList();
                    return quoteRequests.findQuoteRequests(requestIds)
                            .collectMap(QuoteRequest::getId)
                            .flatMapMany(requests -> Flux.fromIterable(list)
                                    .map(project -> toSummary(project, requests.get(project.quoteRequestId()))));
                });
    }

    @Override
    public Mono<ProjectSummaryResponseModel> getProjectAwaitingScheduling(int projectId) {
        return projects.findByIdAndStatus(projectId, ProjectStatus.CREATED)
                .flatMap(project -> quoteRequests.findQuoteRequest(project.quoteRequestId())
                        .map(request -> toSummary(project, request)))
                .switchIfEmpty(Mono.error(() -> new ResourceNotFoundException("Project not found: " + projectId)));
    }

    @Override
    public Mono<QuoteBreakdownResponseDTO> getProjectQuote(int projectId) {
        return projects.findByIdAndStatus(projectId, ProjectStatus.CREATED)
                .switchIfEmpty(Mono.error(() -> new ResourceNotFoundException("Project not found: " + projectId)))
                .flatMap(project -> quotes.getProjectQuote(project.quoteId()));
    }

    private ProjectSummaryResponseModel toSummary(Project project, QuoteRequest request) {
        return new ProjectSummaryResponseModel(project.id(),
                Integer.toString(project.quoteId()), request.getName(), request.getServiceAddress(), project.status());
    }
}
