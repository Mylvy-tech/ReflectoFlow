package com.mylvy.reflectoflow.PresentationLayer.Tracking;

import java.math.BigDecimal;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

// US-28 AC 3: one line of a sent quote (one film on one window or surface)
@Data
@AllArgsConstructor
@NoArgsConstructor
public class TrackingQuoteLineModel {
    private String filmType;
    private BigDecimal areaSqm;
    private BigDecimal pricePerSqm;
    private BigDecimal lineTotal;
}
