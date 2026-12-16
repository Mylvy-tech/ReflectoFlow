package com.mylvy.reflectoflow.BusinessLayer;

import com.mylvy.reflectoflow.DataLayer.quoteRequest.QuoteRequest;
import com.mylvy.reflectoflow.PresentationLayer.Tracking.TrackingResponseModel;
import reactor.core.publisher.Mono;

// US-28: what the tracking page shows about a request: its step, the date of the last change,
// the site evaluation appointment and, once sent, the quote
public interface TrackingProgressService {

    Mono<TrackingResponseModel> describe(QuoteRequest quoteRequest);
}
