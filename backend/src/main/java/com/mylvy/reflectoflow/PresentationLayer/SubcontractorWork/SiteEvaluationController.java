package com.mylvy.reflectoflow.PresentationLayer.SubcontractorWork;

import com.mylvy.reflectoflow.BusinessLayer.SubcontractorWorkService;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/site-evaluations")
public class SiteEvaluationController {

    private final SubcontractorWorkService subcontractorWorkService;

    public SiteEvaluationController(SubcontractorWorkService subcontractorWorkService) {
        this.subcontractorWorkService = subcontractorWorkService;
    }

    @GetMapping(value = "/{siteEvaluationId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public Mono<AssignedWorkResponseModel> getAssignedSiteEvaluation(
            @AuthenticationPrincipal Jwt jwt, @PathVariable int siteEvaluationId) {
        return subcontractorWorkService.getAssignedSiteEvaluation(jwt.getSubject(), siteEvaluationId);
    }
}
