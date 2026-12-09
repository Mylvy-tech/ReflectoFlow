package com.mylvy.reflectoflow.Exceptions.Exceptions;

public class SubcontractorNotAssignableException extends RuntimeException {
    public SubcontractorNotAssignableException(int subcontractorId) {
        super("Subcontractor " + subcontractorId + " is unknown or no longer active");
    }
}
