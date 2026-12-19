package com.mylvy.reflectoflow.DataLayer.quote;

import lombok.RequiredArgsConstructor;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

@Component
@RequiredArgsConstructor
public class QuoteCalculationFailureWriter {

    private final DatabaseClient databaseClient;

    public Mono<Void> save(QuoteCalculationFailure failure) {
        DatabaseClient.GenericExecuteSpec updateSpec = databaseClient.sql("""
                UPDATE quote_calculation_failures
                SET failure_code = :code,
                    failure_detail = :detail,
                    message = :message,
                    failed_at = :failedAt
                WHERE site_evaluation_id = :id
                """)
                .bind("id", failure.siteEvaluationId())
                .bind("code", failure.failureCode())
                .bind("message", failure.message())
                .bind("failedAt", failure.failedAt());

        updateSpec = bindDetail(updateSpec, failure.failureDetail());

        return updateSpec.fetch()
                .rowsUpdated()
                .flatMap(rowsUpdated -> rowsUpdated > 0
                        ? Mono.empty()
                        : insert(failure));
    }

    private Mono<Void> insert(QuoteCalculationFailure failure) {
        DatabaseClient.GenericExecuteSpec insertSpec = databaseClient.sql("""
                INSERT INTO quote_calculation_failures
                    (site_evaluation_id, failure_code, failure_detail, message, failed_at)
                VALUES (:id, :code, :detail, :message, :failedAt)
                """)
                .bind("id", failure.siteEvaluationId())
                .bind("code", failure.failureCode())
                .bind("message", failure.message())
                .bind("failedAt", failure.failedAt());

        insertSpec = bindDetail(insertSpec, failure.failureDetail());

        return insertSpec.then();
    }

    private DatabaseClient.GenericExecuteSpec bindDetail(
            DatabaseClient.GenericExecuteSpec spec,
            String detail
    ) {
        return detail == null
                ? spec.bindNull("detail", String.class)
                : spec.bind("detail", detail);
    }
}