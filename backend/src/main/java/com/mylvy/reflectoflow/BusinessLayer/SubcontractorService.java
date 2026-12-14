package com.mylvy.reflectoflow.BusinessLayer;

import com.mylvy.reflectoflow.DataLayer.Subcontractor.Subcontractor;
import java.util.List;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface SubcontractorService {
    Mono<Subcontractor> addSubcontractor(Subcontractor details);

    Mono<Subcontractor> getSubcontractor(int id);
    Mono<Subcontractor> findSubcontractor(int id);
    Flux<Subcontractor> findSubcontractors(List<Integer> ids);
    Mono<Subcontractor> getActiveLinkedSubcontractor(String clerkUserId);

    Flux<Subcontractor> listInvitationsToRetry();

    Mono<Subcontractor> retryInvitation(int id);

    Mono<Subcontractor> linkAccount(String clerkUserId);
}
