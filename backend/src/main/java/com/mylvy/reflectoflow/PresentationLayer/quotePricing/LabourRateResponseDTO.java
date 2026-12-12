package com.mylvy.reflectoflow.PresentationLayer.quotePricing;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class LabourRateResponseDTO {
    private String labourRateId;
    private BigDecimal hourlyRate;
}
