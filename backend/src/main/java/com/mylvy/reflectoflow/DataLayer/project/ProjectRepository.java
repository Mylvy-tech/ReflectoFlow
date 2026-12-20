package com.mylvy.reflectoflow.DataLayer.project;

import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface ProjectRepository extends ReactiveCrudRepository<Project, Integer> {
    Flux<Project> findAllByStatusOrderByIdDesc(ProjectStatus status);
    Mono<Project> findByIdAndStatus(Integer id, ProjectStatus status);
}
