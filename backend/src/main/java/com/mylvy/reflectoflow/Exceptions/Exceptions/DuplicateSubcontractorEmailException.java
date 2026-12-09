package com.mylvy.reflectoflow.Exceptions.Exceptions;

public class DuplicateSubcontractorEmailException extends RuntimeException {
    public DuplicateSubcontractorEmailException() {
        this(null);
    }

    public DuplicateSubcontractorEmailException(Throwable cause) {
        super("The Subcontractor email is already in use or invited", cause);
    }
}
