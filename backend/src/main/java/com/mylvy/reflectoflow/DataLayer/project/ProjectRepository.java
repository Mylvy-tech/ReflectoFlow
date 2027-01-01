package com.mylvy.reflectoflow.DataLayer.project;

import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.relational.core.sql.LockMode;
import org.springframework.data.relational.repository.Lock;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface ProjectRepository extends ReactiveCrudRepository<Project, Integer> {
    String SCHEDULED_PROJECTS = """
            SELECT p.id AS project_id, p.quote_id, r.name AS client_name,
                   r.street, r.city, r.province, r.postal_code, a.starts_at, a.ends_at
            FROM projects p
            JOIN quote_requests r ON r.id = p.quote_request_id
            JOIN appointments a ON a.project_id = p.id
            WHERE p.status = 'SCHEDULED' AND a.appointment_type = 'INSTALLATION' AND a.status = 'SCHEDULED'
            """;

    @Query(SCHEDULED_PROJECTS + " ORDER BY a.starts_at, p.id")
    Flux<ScheduledProject> findScheduledProjects();

    @Query(SCHEDULED_PROJECTS + " AND p.id = :projectId")
    Mono<ScheduledProject> findScheduledProject(int projectId);

    record FilmWindows(String filmType, long windowCount) {}

    @Query("""
            SELECT w.film_type, SUM(w.quantity) AS window_count
            FROM windows w JOIN quotes q ON q.site_evaluation_id = w.site_evaluation_id
            WHERE q.id = :quoteId
            GROUP BY w.film_type ORDER BY w.film_type
            """)
    Flux<FilmWindows> findWindowsByFilm(int quoteId);

    Flux<Project> findAllByStatusOrderByIdDesc(ProjectStatus status);
    Mono<Project> findByIdAndStatus(Integer id, ProjectStatus status);
    Mono<Project> findByQuoteId(int quoteId);

    @Lock(LockMode.PESSIMISTIC_WRITE)
    Mono<Project> findForUpdateByIdAndStatus(int id, ProjectStatus status);
}
