package com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation;

import com.mylvy.reflectoflow.DataLayer.quote.QuoteEntity;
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

    public static QuoteDetailsResponseDTO from(QuoteEntity quote) {
        return new QuoteDetailsResponseDTO(
                quote.getId(),
                quote.getMaterialAmount(),
                quote.getLabourAmount(),
                quote.getSubtotal(),
                quote.getGstAmount(),
                quote.getQstAmount(),
                quote.getTotalAmount(),
                quote.getStatus(),
                quote.getGstRate(),
                quote.getQstRate(),
                quote.getLabourHours(),
                quote.getHourlyRate()
        );
    }
}
