package com.mylvy.reflectoflow.DataLayer.quote;

import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Mono;

@Repository
public class QuoteProjectReader {
    private final DatabaseClient database;

    public QuoteProjectReader(DatabaseClient database) {
        this.database = database;
    }

    public Mono<Link> findQuoteProjectLink(int quoteId) {
        return database.sql("""
                SELECT q.id, e.quote_request_id
                FROM quotes q
                JOIN site_evaluations e ON e.id = q.site_evaluation_id
                WHERE q.id = :quoteId
                """)
                .bind("quoteId", quoteId)
                .map((row, metadata) -> new Link(
                        row.get("id", Integer.class), row.get("quote_request_id", Integer.class)))
                .one();
    }

    public record Link(int quoteId, int quoteRequestId) {
    }
}
