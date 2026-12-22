package com.mylvy.reflectoflow.PresentationLayer.Tracking;

import java.math.BigDecimal;
import java.time.Instant;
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
    // When the quote was sent, and the last day it can be approved
    private Instant sentAt;
    private Instant expiresAt;
    // US-18: the quote's id (for the "Sign in to approve" link) and its status (SENT, ACCEPTED, EXPIRED)
    private int quoteId;
    private String status;
}
