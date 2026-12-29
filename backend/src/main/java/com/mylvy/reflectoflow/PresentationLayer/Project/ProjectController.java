package com.mylvy.reflectoflow.PresentationLayer.Project;

import com.mylvy.reflectoflow.BusinessLayer.ProjectService;
import com.mylvy.reflectoflow.Exceptions.Exceptions.ResourceNotFoundException;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.QuoteBreakdownResponseDTO;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/projects")
public class ProjectController {
    private final ProjectService projects;

    public ProjectController(ProjectService projects) {
        this.projects = projects;
    }

    @GetMapping(params = "status=SCHEDULED", produces = MediaType.APPLICATION_JSON_VALUE)
    public Flux<ScheduledProjectResponse> getScheduledProjects() {
        return projects.getScheduledProjects();
    }

    @GetMapping(path = "/{projectId}", params = "status=SCHEDULED", produces = MediaType.APPLICATION_JSON_VALUE)
    public Mono<ScheduledProjectResponse.Details> getScheduledProject(@PathVariable String projectId) {
        return projects.getScheduledProject(parseProjectId(projectId));
    }

    @GetMapping(params = "status=CREATED", produces = MediaType.APPLICATION_JSON_VALUE)
    public Flux<ProjectSummaryResponseModel> getProjectsAwaitingScheduling() {
        return projects.getProjectsAwaitingScheduling();
    }

    @GetMapping(path = "/{projectId}/quote", produces = MediaType.APPLICATION_JSON_VALUE)
    public Mono<QuoteBreakdownResponseDTO> getProjectQuote(@PathVariable String projectId) {
        return projects.getProjectQuote(parseProjectId(projectId));
    }

    @GetMapping(path = "/{projectId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public Mono<ProjectSummaryResponseModel> getProjectAwaitingScheduling(@PathVariable String projectId) {
        return projects.getProjectAwaitingScheduling(parseProjectId(projectId));
    }

    private int parseProjectId(String projectId) {
        try {
            return Integer.parseInt(projectId);
        } catch (NumberFormatException invalidId) {
            throw new ResourceNotFoundException("Project not found: " + projectId);
        }
    }
}
