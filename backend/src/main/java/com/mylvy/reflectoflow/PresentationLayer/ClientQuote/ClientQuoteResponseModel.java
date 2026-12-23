package com.mylvy.reflectoflow.PresentationLayer.ClientQuote;

import com.mylvy.reflectoflow.PresentationLayer.Tracking.TrackingQuoteLineModel;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

// US-18: the Client's own quote, with its status and dates. No name, email or address: the Client knows them.
public record ClientQuoteResponseModel(
        int quoteId,
        String status,
        List<TrackingQuoteLineModel> lines,
        BigDecimal labourAmount,
        BigDecimal subtotal,
        BigDecimal gstAmount,
        BigDecimal qstAmount,
        BigDecimal totalAmount,
        Instant sentAt,
        Instant expiresAt,
        Instant respondedAt,
        boolean installationScheduled) {
}
