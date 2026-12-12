package com.mylvy.reflectoflow.DataLayer.quotePricing;

import lombok.Getter;
import org.springframework.data.relational.core.mapping.Column;

import java.util.UUID;

@Getter
public class LabourRateIdentifier {
    @Column("labour_rate_id")
    private String labourRateId;

    public LabourRateIdentifier(String labourRateId) {
        this.labourRateId = labourRateId;
    }

    public LabourRateIdentifier() {
        this.labourRateId = UUID.randomUUID().toString();
    }
}
