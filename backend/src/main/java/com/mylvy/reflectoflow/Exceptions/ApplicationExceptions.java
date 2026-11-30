package com.mylvy.reflectoflow.Exceptions;

import com.mylvy.reflectoflow.Exceptions.Exceptions.InvalidInputException;
import com.mylvy.reflectoflow.Exceptions.Exceptions.NotFoundException;
import reactor.core.publisher.Mono;
public class ApplicationExceptions {
    public static <T> Mono<T> quoteRequestNotFound(String quoteRequestId) {
        return Mono.error(new NotFoundException("Quote request not found with id: " + quoteRequestId));
    }

    public static <T> Mono<T> invalidQuoteRequestId(String quoteRequestId) {
        return Mono.error(new InvalidInputException("Invalid quote request id: " + quoteRequestId));
    }
}
