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
}
