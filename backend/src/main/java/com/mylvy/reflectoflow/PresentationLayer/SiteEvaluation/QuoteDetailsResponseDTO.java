package com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class QuoteDetailsResponseDTO {
    int quoteId;
    private BigDecimal materialAmount;
    private BigDecimal labourAmount;
    private BigDecimal subtotal;
    private BigDecimal gstAmount;
    private BigDecimal qstAmount;
    private BigDecimal totalAmount;
    private String status;

    private BigDecimal gstRate;
    private BigDecimal qstRate;
    private BigDecimal labourHours;
    private BigDecimal hourlyRate;
}
