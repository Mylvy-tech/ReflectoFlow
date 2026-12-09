package com.mylvy.reflectoflow.BusinessLayer;

import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.AssignableSubcontractorResponseModel;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.SiteEvaluationRequestModel;
import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.SiteEvaluationResponseModel;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface SiteEvaluationService {

    Flux<AssignableSubcontractorResponseModel> getAssignableSubcontractors();

    Mono<SiteEvaluationResponseModel> assignSiteEvaluation(String quoteRequestId, SiteEvaluationRequestModel request);
}
