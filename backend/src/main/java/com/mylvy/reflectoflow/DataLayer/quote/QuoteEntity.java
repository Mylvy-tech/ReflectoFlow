
package com.mylvy.reflectoflow.DataLayer.quote;

import java.math.BigDecimal;
import java.time.Instant;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Embedded;
import org.springframework.data.relational.core.mapping.Table;

@Table("quotes")
@Data
@AllArgsConstructor
@NoArgsConstructor
public class QuoteEntity {

    @Id
    private Integer id;

//    @Embedded.Nullable
//    private QuoteEntityIdentifier quoteIdentifier;

    @Column("site_evaluation_id")
    private Integer siteEvaluationId;

    private String status;

    @Column("material_amount")
    private BigDecimal materialAmount;

    @Column("labour_amount")
    private BigDecimal labourAmount;

    private BigDecimal subtotal;

    @Column("gst_rate")
    private BigDecimal gstRate;

    @Column("gst_amount")
    private BigDecimal gstAmount;

    @Column("qst_rate")
    private BigDecimal qstRate;

    @Column("qst_amount")
    private BigDecimal qstAmount;

    @Column("total_amount")
    private BigDecimal totalAmount;

    @Column("labour_hours")
    private BigDecimal labourHours;

    @Column("hourly_rate")
    private BigDecimal hourlyRate;

    @Column("created_at")
    private Instant createdAt;
    // US-28: empty while the quote is a draft; set when the quote is sent (US-17)
    @Column("sent_at")
    private Instant sentAt;
    @Column("expires_at")
    private Instant expiresAt;
    // US-18: when the Client approved the quote (empty until then)
    @Column("responded_at")
    private Instant respondedAt;
}
