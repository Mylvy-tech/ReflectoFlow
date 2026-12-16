package com.mylvy.reflectoflow.PresentationLayer.Tracking;

import java.math.BigDecimal;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

// US-28 AC 3: a sent quote, in Canadian dollars. Only filled once the quote is SENT:
// a draft never leaves the server (AC 4).
@Data
@AllArgsConstructor
@NoArgsConstructor
public class TrackingQuoteModel {
    private List<TrackingQuoteLineModel> lines;
    private BigDecimal labourAmount;
    private BigDecimal subtotal;
    private BigDecimal gstAmount;
    private BigDecimal qstAmount;
    private BigDecimal totalAmount;
}
