package com.mylvy.reflectoflow.DataLayer.quotePricing;
import java.math.BigDecimal;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Embedded;
import org.springframework.data.relational.core.mapping.Table;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Table("labour_rate")
@Data
@AllArgsConstructor
@NoArgsConstructor
public class LabourRate {
    @Id
    private Integer id;

    @Embedded.Nullable
    private LabourRateIdentifier labourRateIdentifier;

    @Column("hourly_rate")
    private BigDecimal hourlyRate;

    @Column("updated_at")
    private Instant updatedAt;
}
