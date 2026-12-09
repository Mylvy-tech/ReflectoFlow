package com.mylvy.reflectoflow.BusinessLayer;

import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequest;
import com.mylvy.reflectoflow.PresentationLayer.Tracking.TrackingResponseModel;
import reactor.core.publisher.Mono;

public interface TrackingLinkService {

    // Saves a new tracking link for a saved request and returns its token (AC 5: only the hash is stored).
    // A database error is NOT hidden: it reaches the caller, so the transaction can be cancelled.
    Mono<String> createLink(QuoteRequest quoteRequest);

    // Emails the tracking link to the Visitor, in their language (AC 1).
    // Never fails: a failed email is logged and the request stays saved (DoD).
    Mono<Void> sendLink(QuoteRequest quoteRequest, String token);

    // The request behind a token (AC 2). Errors: NotFoundException for an unknown token (AC 4),
    // TrackingLinkExpiredException for an expired one (AC 3).
    Mono<TrackingResponseModel> getTrackedRequest(String token);
}
