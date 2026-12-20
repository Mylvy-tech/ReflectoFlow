package com.mylvy.reflectoflow.PresentationLayer.Project;

import com.mylvy.reflectoflow.BusinessLayer.ProjectService;
import com.mylvy.reflectoflow.Exceptions.Exceptions.ResourceNotFoundException;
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

    @GetMapping(params = "status=CREATED", produces = MediaType.APPLICATION_JSON_VALUE)
    public Flux<ProjectSummaryResponseModel> getProjectsAwaitingScheduling() {
        return projects.getProjectsAwaitingScheduling();
    }

    @GetMapping(path = "/{projectId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public Mono<ProjectSummaryResponseModel> getProjectAwaitingScheduling(@PathVariable String projectId) {
        try {
            return projects.getProjectAwaitingScheduling(Integer.parseInt(projectId));
        } catch (NumberFormatException invalidId) {
            return Mono.error(new ResourceNotFoundException("Project not found: " + projectId));
        }
    }
}
