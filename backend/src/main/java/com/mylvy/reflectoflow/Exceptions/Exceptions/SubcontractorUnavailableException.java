package com.mylvy.reflectoflow.Exceptions.Exceptions;

public class SubcontractorUnavailableException extends RuntimeException {
    public SubcontractorUnavailableException() {
        super("The Subcontractor already has a site evaluation at that time");
    }
}
