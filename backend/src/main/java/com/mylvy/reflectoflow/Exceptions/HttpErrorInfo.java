package com.mylvy.reflectoflow.Exceptions;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Getter;
import org.springframework.http.HttpStatus;

import java.time.ZonedDateTime;

@Getter
public class HttpErrorInfo {

    private final ZonedDateTime timestamp;
    private final String path;
    private final HttpStatus httpStatus;
    private final String message;
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private final String code;

    public HttpErrorInfo(HttpStatus httpStatus, String path, String message) {
        this(httpStatus, path, message, null);
    }

    public HttpErrorInfo(HttpStatus httpStatus, String path, String message, String code) {
        timestamp = ZonedDateTime.now();
        this.httpStatus = httpStatus;
        this.path = path;
        this.message = message;
        this.code = code;
    }
}

