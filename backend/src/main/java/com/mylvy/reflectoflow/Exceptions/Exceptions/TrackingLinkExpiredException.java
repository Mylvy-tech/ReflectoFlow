package com.mylvy.reflectoflow.Exceptions.Exceptions;

// The tracking link exists but its validity period is over: the API answers 410 Gone
public class TrackingLinkExpiredException extends RuntimeException {
    public TrackingLinkExpiredException(String message) {
        super(message);
    }
}
