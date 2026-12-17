package com.mylvy.reflectoflow.PresentationLayer.Tracking;

// US-28 AC 1: the step of the request the Visitor sees on the tracking page
public enum TrackingStep {
    RECEIVED,
    EVALUATION_SCHEDULED,
    QUOTE_IN_PREPARATION,
    QUOTE_SENT,
    CANCELLED
}
