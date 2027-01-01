package com.mylvy.reflectoflow.BusinessLayer;

import com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation.AssignableSubcontractorResponseModel;
import reactor.core.publisher.Flux;

public interface InstallationService {

    Flux<AssignableSubcontractorResponseModel> getAvailableSubcontractors(int projectId);
}
