package com.mylvy.reflectoflow.Exceptions.Exceptions;

public final class SubcontractorAccountCheckUnavailableException extends RuntimeException {
    public SubcontractorAccountCheckUnavailableException(Throwable cause) {
        super("The Clerk account could not be checked", cause);
    }
}
