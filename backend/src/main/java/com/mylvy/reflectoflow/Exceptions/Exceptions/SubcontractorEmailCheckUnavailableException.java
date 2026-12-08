package com.mylvy.reflectoflow.Exceptions.Exceptions;

public final class SubcontractorEmailCheckUnavailableException extends RuntimeException {
    public SubcontractorEmailCheckUnavailableException(Throwable cause) {
        super("The Subcontractor email could not be checked", cause);
    }
}
