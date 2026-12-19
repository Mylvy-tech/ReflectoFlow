package com.mylvy.reflectoflow.Exceptions.Exceptions;

public class QuoteCalculationException extends RuntimeException {

    private final String code;
    private final String detail;

    public QuoteCalculationException(String code, String detail, String message) {
        super(message);
        this.code = code;
        this.detail = detail;
    }

    public String getCode() { return code; }
    public String getDetail() { return detail; }
}