package com.mylvy.reflectoflow.DataLayer.project;

import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;

public interface ProjectRepository extends ReactiveCrudRepository<Project, Integer> {
    Flux<Project> findAllByStatusOrderByIdDesc(ProjectStatus status);
}
