package com.mylvy.reflectoflow.Exceptions.Exceptions;

public class AppointmentUnavailableException extends RuntimeException {
    public AppointmentUnavailableException() {
        super("appointment.unavailable");
    }
}
