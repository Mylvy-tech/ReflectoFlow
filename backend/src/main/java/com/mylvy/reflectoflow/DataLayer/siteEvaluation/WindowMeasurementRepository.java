package com.mylvy.reflectoflow.DataLayer.siteEvaluation;

import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;

public interface WindowMeasurementRepository extends ReactiveCrudRepository<WindowMeasurement, Integer> {
    Flux<WindowMeasurement> findAllBySiteEvaluationIdOrderById(int siteEvaluationId);
}
