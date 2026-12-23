package com.mylvy.reflectoflow.DataLayer.project;

import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import org.springframework.data.r2dbc.repository.Modifying;
import org.springframework.data.r2dbc.repository.Query;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface ProjectRepository extends ReactiveCrudRepository<Project, Integer> {
    Flux<Project> findAllByStatusOrderByIdDesc(ProjectStatus status);
    Mono<Project> findByIdAndStatus(Integer id, ProjectStatus status);
    Mono<Project> findByQuoteId(int quoteId);

    @Modifying
    @Query("UPDATE projects SET status = 'SCHEDULED' WHERE id = :projectId AND status = 'CREATED'")
    Mono<Integer> markScheduled(int projectId);
}
