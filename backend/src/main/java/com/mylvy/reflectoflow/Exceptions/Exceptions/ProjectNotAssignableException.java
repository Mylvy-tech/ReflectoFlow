package com.mylvy.reflectoflow.Exceptions.Exceptions;

public class ProjectNotAssignableException extends RuntimeException {
    public ProjectNotAssignableException(int projectId) {
        super("Project " + projectId + " has no booked installation time");
    }
}
