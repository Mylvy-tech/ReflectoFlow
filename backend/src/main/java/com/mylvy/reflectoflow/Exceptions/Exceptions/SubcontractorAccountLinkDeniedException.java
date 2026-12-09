package com.mylvy.reflectoflow.Exceptions.Exceptions;

public final class SubcontractorAccountLinkDeniedException extends RuntimeException {
    public SubcontractorAccountLinkDeniedException() {
        super("The Clerk account could not be linked to a Subcontractor invitation");
    }
}
