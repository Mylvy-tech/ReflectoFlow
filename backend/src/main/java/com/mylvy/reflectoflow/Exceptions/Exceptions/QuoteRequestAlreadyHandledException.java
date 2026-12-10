package com.mylvy.reflectoflow.Exceptions.Exceptions;

public class QuoteRequestAlreadyHandledException extends RuntimeException {
    public QuoteRequestAlreadyHandledException() {
        this(null);
    }

    public QuoteRequestAlreadyHandledException(Throwable cause) {
        super("The quote request is no longer a new request", cause);
    }
}
