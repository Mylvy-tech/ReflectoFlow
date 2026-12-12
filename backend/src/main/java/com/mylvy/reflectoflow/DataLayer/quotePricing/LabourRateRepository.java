package com.mylvy.reflectoflow.DataLayer.quotePricing;


import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Mono;

public interface LabourRateRepository extends ReactiveCrudRepository<LabourRate, Integer> {

    Mono<LabourRate> findAllByLabourRateIdentifier_LabourRateId(String labourRateIdentifierLabourRateId);

    Mono<LabourRate> findFirstBy();
}
