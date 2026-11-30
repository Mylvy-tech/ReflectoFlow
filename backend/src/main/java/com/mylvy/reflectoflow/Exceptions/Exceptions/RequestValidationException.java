package com.mylvy.reflectoflow.Exceptions.Exceptions;

import java.util.Map;
import lombok.Getter;

/** Thrown when a request has missing or invalid fields. Holds one message key per field. */
@Getter
public class RequestValidationException extends RuntimeException {

    private final Map<String, String> messageKeyByField;

    public RequestValidationException(Map<String, String> messageKeyByField) {
        super("Invalid request fields: " + messageKeyByField.keySet());
        this.messageKeyByField = messageKeyByField;
    }
}