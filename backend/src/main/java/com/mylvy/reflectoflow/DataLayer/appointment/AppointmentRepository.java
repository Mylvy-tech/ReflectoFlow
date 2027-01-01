package com.mylvy.reflectoflow.DataLayer.appointment;

import java.time.Instant;
import java.util.Collection;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface AppointmentRepository extends ReactiveCrudRepository<Appointment, Integer> {
    Mono<Appointment> findByProjectId(int projectId);
    Flux<Appointment> findAllByProjectIdInOrderByStartsAtAscProjectIdAsc(Collection<Integer> projectIds);
    Flux<Appointment> findAllByStartsAtBeforeAndEndsAtAfter(Instant end, Instant start);

    @Query("""
            SELECT p.quote_id, r.street, r.city, a.starts_at, a.ends_at
            FROM projects p
            JOIN quotes q ON q.id = p.quote_id
            JOIN quote_requests r ON r.id = p.quote_request_id
            LEFT JOIN appointments a ON a.project_id = p.id
            WHERE LOWER(TRIM(r.email)) IN (:emails) AND q.status = 'ACCEPTED'
              AND ((p.status = 'CREATED' AND a.id IS NULL)
                OR (p.status = 'SCHEDULED' AND a.appointment_type = 'INSTALLATION' AND a.status = 'SCHEDULED'))
            ORDER BY a.starts_at, p.id DESC
            """)
    Flux<ClientInstallation> findClientInstallations(Collection<String> emails);
}
