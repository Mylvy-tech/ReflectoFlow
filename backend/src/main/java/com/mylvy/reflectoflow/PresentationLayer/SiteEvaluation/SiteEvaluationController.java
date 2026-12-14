package com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation;

import com.mylvy.reflectoflow.BusinessLayer.SiteEvaluationService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

@RestController("siteEvaluationSubmissionController")
@RequestMapping("/api/site-evaluations")
public class SiteEvaluationController {

    private final SiteEvaluationService service;

    public SiteEvaluationController(SiteEvaluationService service) {
        this.service = service;
    }

    @PatchMapping("/{siteEvaluationId}")
    @PreAuthorize("hasRole('SUBCONTRACTOR')")
    public Mono<ResponseEntity<SiteEvaluationSubmissionResponseDTO>> submitSiteEvaluation(
            @PathVariable int siteEvaluationId, @AuthenticationPrincipal Jwt jwt,
            @RequestBody SiteEvaluationSubmissionRequest request) {
        return service.submitSiteEvaluation(siteEvaluationId, jwt.getSubject(), request).map(ResponseEntity::ok);
    }
}
