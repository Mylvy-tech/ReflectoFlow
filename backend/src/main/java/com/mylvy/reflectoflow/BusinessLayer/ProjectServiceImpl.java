package com.mylvy.reflectoflow.BusinessLayer;

import com.mylvy.reflectoflow.DataLayer.project.Project;
import com.mylvy.reflectoflow.DataLayer.project.ProjectRepository;
import com.mylvy.reflectoflow.DataLayer.project.ProjectStatus;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequest;
import com.mylvy.reflectoflow.Exceptions.Exceptions.ResourceNotFoundException;
import com.mylvy.reflectoflow.PresentationLayer.Project.ProjectSummaryResponseModel;
import java.util.UUID;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Service
public class ProjectServiceImpl implements ProjectService {
    private final ProjectRepository projects;
    private final QuoteProjectLookup quotes;
    private final QuoteRequestService quoteRequests;

    public ProjectServiceImpl(ProjectRepository projects, QuoteProjectLookup quotes, QuoteRequestService quoteRequests) {
        this.projects = projects;
        this.quotes = quotes;
        this.quoteRequests = quoteRequests;
    }

    @Override
    public Mono<Void> createInstallationJob(String quoteId, String quoteRequestId) {
        return quotes.findByQuoteId(quoteId)
                .flatMap(link -> quoteRequests.findQuoteRequest(link.quoteRequestId())
                        .filter(request -> request.getQuoteRequestIdentifier().getQuoteRequestId().equals(quoteRequestId))
                        .map(request -> Project.awaitingScheduling(link.quoteId(), request.getId())))
                .switchIfEmpty(Mono.error(() -> new IllegalArgumentException("Quote and Quote Request do not match")))
                .flatMap(projects::save)
                .then();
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
    public Mono<ProjectSummaryResponseModel> getProjectAwaitingScheduling(String projectId) {
        UUID id;
        try {
            id = UUID.fromString(projectId);
        } catch (IllegalArgumentException invalidId) {
            return Mono.error(new ResourceNotFoundException("Project not found: " + projectId));
        }

        return projects.findByProjectIdAndStatus(id, ProjectStatus.CREATED)
                .flatMap(project -> quoteRequests.findQuoteRequest(project.quoteRequestId())
                        .map(request -> toSummary(project, request)))
                .switchIfEmpty(Mono.error(() -> new ResourceNotFoundException("Project not found: " + projectId)));
    }

    private ProjectSummaryResponseModel toSummary(Project project, QuoteRequest request) {
        return new ProjectSummaryResponseModel(project.projectId(), project.id().toString(),
                Integer.toString(project.quoteId()), request.getName(), request.getServiceAddress(), project.status());
    }
}
