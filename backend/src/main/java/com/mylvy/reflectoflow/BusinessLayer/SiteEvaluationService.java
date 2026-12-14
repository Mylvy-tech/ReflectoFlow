package com.mylvy.reflectoflow.BusinessLayer;

import com.mylvy.reflectoflow.DataLayer.siteEvaluation.AssignedSiteEvaluation;
import com.mylvy.reflectoflow.DataLayer.siteEvaluation.WindowMeasurement;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.AssignableSubcontractorResponseModel;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.ScheduledSiteEvaluationResponseModel;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.SiteEvaluationRequestModel;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.SiteEvaluationResponseModel;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.SiteEvaluationSubmissionRequest;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.SiteEvaluationSubmissionResponseDTO;
import java.time.Instant;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface SiteEvaluationService {

    Flux<AssignableSubcontractorResponseModel> getAssignableSubcontractors();

    Mono<SiteEvaluationResponseModel> assignSiteEvaluation(String quoteRequestId, SiteEvaluationRequestModel request);

    Flux<ScheduledSiteEvaluationResponseModel> getScheduledSiteEvaluations();

    Mono<ScheduledSiteEvaluationResponseModel> getScheduledSiteEvaluation(int siteEvaluationId);

    Mono<SiteEvaluationResponseModel> changeSiteEvaluation(int siteEvaluationId, SiteEvaluationRequestModel request);

    Mono<AssignedSiteEvaluation> getAssignedEvaluation(int siteEvaluationId, int subcontractorId);

    Flux<AssignedSiteEvaluation> getUpcomingEvaluations(int subcontractorId, Instant since);

    Flux<AssignedSiteEvaluation> getCompletedEvaluations(int subcontractorId);

    Flux<WindowMeasurement> getWindowMeasurements(int siteEvaluationId);

    Mono<SiteEvaluationSubmissionResponseDTO> submitSiteEvaluation(int id, String clerkSubject,
                                                                   SiteEvaluationSubmissionRequest request);
}
