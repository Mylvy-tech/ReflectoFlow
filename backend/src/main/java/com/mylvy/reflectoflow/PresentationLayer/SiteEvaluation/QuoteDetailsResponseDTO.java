
package com.mylvy.reflectoflow.PresentationLayer.SiteEvaluation;

import com.mylvy.reflectoflow.DataLayer.quote.QuoteEntity;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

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

    private List<LineItem> lineItems;

    // Preserve the previous constructor for existing usages.
    public QuoteDetailsResponseDTO(
            int quoteId,
            BigDecimal materialAmount,
            BigDecimal labourAmount,
            BigDecimal subtotal,
            BigDecimal gstAmount,
            BigDecimal qstAmount,
            BigDecimal totalAmount,
            String status,
            BigDecimal gstRate,
            BigDecimal qstRate,
            BigDecimal labourHours,
            BigDecimal hourlyRate
    ) {
        this(
                quoteId,
                materialAmount,
                labourAmount,
                subtotal,
                gstAmount,
                qstAmount,
                totalAmount,
                status,
                gstRate,
                qstRate,
                labourHours,
                hourlyRate,
                List.of()
        );
    }

    public record LineItem(
            String description,
            BigDecimal quantity,
            String unit,
            BigDecimal unitPrice,
            BigDecimal lineTotal
    ) {
    }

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
