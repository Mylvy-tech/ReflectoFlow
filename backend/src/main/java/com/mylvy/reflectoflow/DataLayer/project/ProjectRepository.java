package com.mylvy.reflectoflow.DataLayer.project;

import org.springframework.data.relational.core.sql.LockMode;
import org.springframework.data.relational.repository.Lock;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface ProjectRepository extends ReactiveCrudRepository<Project, Integer> {
    Flux<Project> findAllByStatusOrderByIdDesc(ProjectStatus status);
    Mono<Project> findByIdAndStatus(Integer id, ProjectStatus status);
    Mono<Project> findByQuoteId(int quoteId);

    @Lock(LockMode.PESSIMISTIC_WRITE)
    Mono<Project> findForUpdateByIdAndStatus(int id, ProjectStatus status);
}
