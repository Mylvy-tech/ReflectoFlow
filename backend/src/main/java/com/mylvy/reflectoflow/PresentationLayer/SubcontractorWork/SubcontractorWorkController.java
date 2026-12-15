package com.mylvy.reflectoflow.PresentationLayer.SubcontractorWork;

import com.mylvy.reflectoflow.BusinessLayer.SubcontractorWorkService;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.SiteEvaluationStatus;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/api/subcontractors/me")
public class SubcontractorWorkController {

    private final SubcontractorWorkService subcontractorWorkService;

    public SubcontractorWorkController(SubcontractorWorkService subcontractorWorkService) {
        this.subcontractorWorkService = subcontractorWorkService;
    }

    @GetMapping(value = "/work", produces = MediaType.APPLICATION_JSON_VALUE)
    public Flux<AssignedWorkResponseModel> getAssignedWork(@AuthenticationPrincipal Jwt jwt,
                                                           @RequestParam(required = false) SiteEvaluationStatus status) {
        if (status == SiteEvaluationStatus.COMPLETED) {
            return subcontractorWorkService.getCompletedWork(jwt.getSubject());
        }
        return subcontractorWorkService.getAssignedWork(jwt.getSubject());
    }

    @GetMapping(value = "/notifications", produces = MediaType.APPLICATION_JSON_VALUE)
    public Flux<NotificationResponseModel> getNotifications(@AuthenticationPrincipal Jwt jwt) {
        return subcontractorWorkService.getNotifications(jwt.getSubject());
    }

    @PostMapping("/notifications/{notificationId}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public Mono<Void> dismissNotification(@AuthenticationPrincipal Jwt jwt, @PathVariable int notificationId) {
        return subcontractorWorkService.dismissNotification(jwt.getSubject(), notificationId);
    }
}
