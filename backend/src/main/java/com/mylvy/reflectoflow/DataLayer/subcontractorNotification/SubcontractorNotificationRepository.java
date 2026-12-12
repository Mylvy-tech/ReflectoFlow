package com.mylvy.reflectoflow.DataLayer.subcontractorNotification;

import java.time.Instant;
import org.springframework.data.r2dbc.repository.Modifying;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface SubcontractorNotificationRepository extends ReactiveCrudRepository<SubcontractorNotification, Integer> {

    @Query("""
            SELECT n.id, n.kind, n.site_evaluation_id, n.previous_starts_at, n.new_starts_at, n.created_at,
                   q.street, q.city, q.province, q.postal_code
            FROM subcontractor_notifications n
            JOIN site_evaluations e ON e.id = n.site_evaluation_id
            JOIN quote_requests q ON q.id = e.quote_request_id
            WHERE n.subcontractor_id = :subcontractorId AND n.read_at IS NULL
            ORDER BY n.created_at DESC, n.id DESC
            """)
    Flux<SubcontractorNotificationView> findUnreadForSubcontractor(int subcontractorId);

    @Modifying
    @Query("""
            UPDATE subcontractor_notifications SET read_at = :readAt
            WHERE id = :id AND subcontractor_id = :subcontractorId AND read_at IS NULL
            """)
    Mono<Integer> markRead(int id, int subcontractorId, Instant readAt);
}
