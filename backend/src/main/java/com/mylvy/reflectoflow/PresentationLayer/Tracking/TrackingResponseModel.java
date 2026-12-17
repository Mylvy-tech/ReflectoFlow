package com.mylvy.reflectoflow.PresentationLayer.Tracking;

import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequestStatus;
import com.mylvy.reflectoflow.DataLayer.quoteRequest.RequestedProjectType;
import java.time.Instant;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

// What the tracking page may show (AC 2). Never add the name, email, phone or address:
// anyone who has the link can read this.
@Data
@AllArgsConstructor
@NoArgsConstructor
public class TrackingResponseModel {
    private String quoteRequestId;
    private Instant requestedAt;
    private QuoteRequestStatus status;
    private RequestedProjectType projectType;

    // US-28 AC 1: the current step and when it last changed
    private TrackingStep step;
    private Instant lastChangedAt;
    // US-28 AC 2: the site evaluation appointment, null until the Owner schedules it
    private Instant evaluationStartsAt;
    private Instant evaluationEndsAt;
    // US-28 AC 3: null until the quote is sent
    private TrackingQuoteModel quote;
}
