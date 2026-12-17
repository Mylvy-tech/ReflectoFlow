
package com.mylvy.reflectoflow.DataLayer.quote;

import java.time.Instant;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

@Table("quote_calculation_failures")
public record QuoteCalculationFailure(
        @Id
        @Column("site_evaluation_id")
        Integer siteEvaluationId,

        @Column("failure_code")
        String failureCode,

        @Column("failure_detail")
        String failureDetail,


        String message,

        @Column("failed_at")
        Instant failedAt
) {
}
