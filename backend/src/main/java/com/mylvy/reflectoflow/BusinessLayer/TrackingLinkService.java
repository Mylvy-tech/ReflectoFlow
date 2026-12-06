package com.mylvy.reflectoflow.BusinessLayer;

import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequest;
import com.mylvy.reflectoflow.PresentationLayer.Tracking.TrackingResponseModel;
import reactor.core.publisher.Mono;

public interface TrackingLinkService {

    // Creates a tracking link for a saved request and emails it to the Visitor (AC 1).
    // Never fails: if something goes wrong, it is logged and the request stays saved (DoD).
    Mono<Void> createAndSendLink(QuoteRequest quoteRequest);

    // The request behind a token (AC 2). Errors: NotFoundException for an unknown token (AC 4),
    // TrackingLinkExpiredException for an expired one (AC 3).
    Mono<TrackingResponseModel> getTrackedRequest(String token);
}
