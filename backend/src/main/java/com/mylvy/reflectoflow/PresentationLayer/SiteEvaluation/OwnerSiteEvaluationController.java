package com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation;

import com.mylvy.reflectoflow.BusinessLayer.SiteEvaluationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/owner")
public class OwnerSiteEvaluationController {

    private final SiteEvaluationService siteEvaluationService;

    public OwnerSiteEvaluationController(SiteEvaluationService siteEvaluationService) {
        this.siteEvaluationService = siteEvaluationService;
    }

    @GetMapping(value = "/subcontractors", produces = MediaType.APPLICATION_JSON_VALUE)
    public Flux<AssignableSubcontractorResponseModel> getAssignableSubcontractors() {
        return siteEvaluationService.getAssignableSubcontractors();
    }

    @PostMapping(value = "/quote-requests/{quoteRequestId}/site-evaluation", produces = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public Mono<SiteEvaluationResponseModel> assignSiteEvaluation(
            @PathVariable String quoteRequestId, @Valid @RequestBody Mono<SiteEvaluationRequestModel> request) {
        return request.flatMap(body -> siteEvaluationService.assignSiteEvaluation(quoteRequestId, body));
    }

    @GetMapping(value = "/site-evaluations", produces = MediaType.APPLICATION_JSON_VALUE)
    public Flux<ScheduledSiteEvaluationResponseModel> getScheduledSiteEvaluations() {
        return siteEvaluationService.getScheduledSiteEvaluations();
    }

    @GetMapping(value = "/site-evaluations/{siteEvaluationId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public Mono<ScheduledSiteEvaluationResponseModel> getScheduledSiteEvaluation(@PathVariable int siteEvaluationId) {
        return siteEvaluationService.getScheduledSiteEvaluation(siteEvaluationId);
    }

    @PutMapping(value = "/site-evaluations/{siteEvaluationId}", produces = MediaType.APPLICATION_JSON_VALUE)
    public Mono<SiteEvaluationResponseModel> changeSiteEvaluation(
            @PathVariable int siteEvaluationId, @Valid @RequestBody Mono<SiteEvaluationRequestModel> request) {
        return request.flatMap(body -> siteEvaluationService.changeSiteEvaluation(siteEvaluationId, body));
    }
}
