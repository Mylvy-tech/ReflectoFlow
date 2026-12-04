package com.mylvy.reflectoflow.Exceptions;

import java.util.List;
import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public class ValidationErrorInfo extends HttpErrorInfo {

    private final List<FieldValidationError> errors;

    public ValidationErrorInfo(HttpStatus httpStatus, String path, String message, List<FieldValidationError> errors) {
        super(httpStatus, path, message);
        this.errors = errors;
    }

    /** One invalid field and the message to show for it. */
    public record FieldValidationError(String field, String message) {
    }
}