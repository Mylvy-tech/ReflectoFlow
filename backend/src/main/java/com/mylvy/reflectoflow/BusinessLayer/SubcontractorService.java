package com.mylvy.reflectoflow.BusinessLayer;

import com.mylvy.reflectoflow.DataLayer.Subcontractor.Subcontractor;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface SubcontractorService {
    Mono<Subcontractor> addSubcontractor(Subcontractor details);

    Mono<Subcontractor> getSubcontractor(int id);

    Flux<Subcontractor> listInvitationsToRetry();

    Mono<Subcontractor> retryInvitation(int id);

    Mono<Subcontractor> linkAccount(String clerkUserId);

    Mono<String> send(String email, int subcontractorId);
}
