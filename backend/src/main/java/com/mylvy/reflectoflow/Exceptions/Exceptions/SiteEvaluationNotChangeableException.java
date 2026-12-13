package com.mylvy.reflectoflow.Exceptions.Exceptions;

public class SiteEvaluationNotChangeableException extends RuntimeException {
    public SiteEvaluationNotChangeableException(int siteEvaluationId) {
        super("Site evaluation " + siteEvaluationId + " can no longer be changed");
    }
}
