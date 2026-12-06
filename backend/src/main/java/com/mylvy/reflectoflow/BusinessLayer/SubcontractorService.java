package com.mylvy.reflectoflow.BusinessLayer;

import com.mylvy.reflectoflow.DataLayer.Subcontractor.Subcontractor;
import reactor.core.publisher.Mono;

public interface SubcontractorService {
    Mono<Subcontractor> addSubcontractor(Subcontractor details);

    Mono<String> send(String email, int subcontractorId);
}
