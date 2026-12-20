package com.mylvy.reflectoflow;

import org.springframework.r2dbc.core.DatabaseClient;
import reactor.core.publisher.Mono;

public final class ProjectTestFixtures {
    private ProjectTestFixtures() {
    }

    public static Mono<Void> seedQuote(DatabaseClient database, int id, String requestId, String clientName) {
        return database.sql("""
                INSERT INTO quote_requests (id,quote_request_id,name,email,phone,street,city,province,postal_code,
                    project_type,requested_window_count,requested_at,status)
                VALUES (:id,:requestId,:clientName,'client@example.org','5145551234','123 Main','Montreal',
                    'QC','H1A 1A1','RESIDENTIAL',1,NOW(),'QUOTED')
                """).bind("id", id).bind("requestId", requestId).bind("clientName", clientName).then()
                .then(database.sql("""
                        INSERT INTO subcontractors (id,full_name,email,phone,active,invitation_status)
                        VALUES (:id,'Alex',:email,'5145551235',TRUE,'PENDING')
                        """).bind("id", id).bind("email", "owner-project-" + id + "@example.org").then())
                .then(database.sql("""
                        INSERT INTO site_evaluations (id,quote_request_id,subcontractor_id,starts_at,ends_at,assigned_at,status)
                        VALUES (:id,:id,:id,'2026-01-01 09:00:00','2026-01-01 10:00:00',NOW(),'COMPLETED')
                        """).bind("id", id).then())
                .then(database.sql("""
                        INSERT INTO quotes (id,site_evaluation_id,status,material_amount,labour_amount,subtotal,
                            gst_amount,qst_amount,total_amount,labour_hours,hourly_rate,sent_at,expires_at)
                        VALUES (:id,:id,'SENT',60,40,100,5,9.98,114.98,1,40,'2026-01-03 09:00:00','2026-02-03 09:00:00')
                        """).bind("id", id).then());
    }

    public static Mono<Void> removeQuote(DatabaseClient database, int id) {
        return database.sql("DELETE FROM projects WHERE quote_id = :id").bind("id", id).then()
                .then(database.sql("DELETE FROM quotes WHERE id = :id").bind("id", id).then())
                .then(database.sql("DELETE FROM site_evaluations WHERE id = :id").bind("id", id).then())
                .then(database.sql("DELETE FROM subcontractors WHERE id = :id").bind("id", id).then())
                .then(database.sql("DELETE FROM quote_requests WHERE id = :id").bind("id", id).then());
    }
}
