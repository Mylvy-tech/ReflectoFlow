package com.mylvy.reflectoflow.PresentationLayer.Installation;

import com.mylvy.reflectoflow.BusinessLayer.InstallationService;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.AssignableSubcontractorResponseModel;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;

@RestController
@RequestMapping("/api/projects")
public class InstallationController {

    private final InstallationService installationService;

    public InstallationController(InstallationService installationService) {
        this.installationService = installationService;
    }

    @GetMapping(value = "/{projectId}/available-subcontractors", produces = MediaType.APPLICATION_JSON_VALUE)
    public Flux<AssignableSubcontractorResponseModel> getAvailableSubcontractors(@PathVariable int projectId) {
        return installationService.getAvailableSubcontractors(projectId);
    }
}
