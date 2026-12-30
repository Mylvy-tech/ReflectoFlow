package com.mylvy.reflectoflow.PresentationLayer.ClientRequest;

import java.time.Instant;

// US-11: one line of "My requests". No email, phone or address: the page does not need them.
public record ClientRequestResponseModel(String quoteRequestId, Instant requestedAt, String projectType,
                                         String status) {
}
