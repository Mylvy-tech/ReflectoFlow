package com.mylvy.reflectoflow.Exceptions;

import com.mylvy.reflectoflow.Exceptions.Exceptions.*;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import static org.springframework.http.HttpStatus.*;
import static org.springframework.http.HttpStatus.UNPROCESSABLE_ENTITY;
import org.springframework.http.server.reactive.ServerHttpRequest;

import org.springframework.context.MessageSource;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.ServerWebInputException;
import org.springframework.web.bind.support.WebExchangeBindException;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;


@RestControllerAdvice
public class GlobalControllerExceptionHandler {

    private final MessageSource messageSource;

    public GlobalControllerExceptionHandler(MessageSource messageSource) {
        this.messageSource = messageSource;
    }

    @ResponseStatus(NOT_FOUND)
    @ExceptionHandler(NotFoundException.class)
    public HttpErrorInfo handleNotFoundException(ServerHttpRequest request, Exception ex) {
        return createHttpErrorInfo(NOT_FOUND, request, ex);
    }

    @ResponseStatus(NOT_FOUND)
    @ExceptionHandler(ResourceNotFoundException.class)
    public HttpErrorInfo handleResourceNotFoundException(ServerHttpRequest request, Exception ex) {
        return createHttpErrorInfo(NOT_FOUND, request, ex);
    }

    // A tracking link that worked before but is too old (US-27): the page shows "link expired"
    @ResponseStatus(GONE)
    @ExceptionHandler(TrackingLinkExpiredException.class)
    public HttpErrorInfo handleTrackingLinkExpired(ServerHttpRequest request, Exception ex) {
        return createHttpErrorInfo(GONE, request, ex);
    }

    @ResponseStatus(UNPROCESSABLE_ENTITY)
    @ExceptionHandler(InvalidInputException.class)
    public HttpErrorInfo handleInvalidInputException(ServerHttpRequest request, Exception ex) {
        return createHttpErrorInfo(UNPROCESSABLE_ENTITY, request, ex);
    }

    @ResponseStatus(CONFLICT)
    @ExceptionHandler(AppointmentUnavailableException.class)
    public HttpErrorInfo handleAppointmentUnavailable(ServerWebExchange exchange) {
        String code = "appointment.unavailable";
        return new HttpErrorInfo(CONFLICT, exchange.getRequest().getPath().value(),
                translate(code, localeOf(exchange)), code);
    }

    @ResponseStatus(CONFLICT)
    @ExceptionHandler(ProjectNotAssignableException.class)
    public HttpErrorInfo handleProjectNotAssignable(ServerWebExchange exchange) {
        String code = "installation.project.notAssignable";
        return new HttpErrorInfo(CONFLICT, exchange.getRequest().getPath().value(),
                translate(code, localeOf(exchange)), code);
    }

    @ResponseStatus(CONFLICT)
    @ExceptionHandler(DuplicateSubcontractorEmailException.class)
    public ValidationErrorInfo handleDuplicateSubcontractorEmail(ServerWebExchange exchange) {
        String code = "subcontractor.email.duplicate";
        String message = translate(code, localeOf(exchange));
        return new ValidationErrorInfo(CONFLICT, exchange.getRequest().getPath().value(), message,
                List.of(new ValidationErrorInfo.FieldValidationError("email", message, code)));
    }

    @ResponseStatus(CONFLICT)
    @ExceptionHandler(SubcontractorUnavailableException.class)
    public ValidationErrorInfo handleSubcontractorUnavailable(ServerWebExchange exchange) {
        return conflictOnField(exchange, "subcontractorId", "siteEvaluation.subcontractor.unavailable");
    }

    @ResponseStatus(CONFLICT)
    @ExceptionHandler(SubcontractorNotAssignableException.class)
    public ValidationErrorInfo handleSubcontractorNotAssignable(ServerWebExchange exchange) {
        return conflictOnField(exchange, "subcontractorId", "siteEvaluation.subcontractor.notAssignable");
    }

    @ResponseStatus(CONFLICT)
    @ExceptionHandler(SiteEvaluationNotChangeableException.class)
    public ValidationErrorInfo handleSiteEvaluationNotChangeable(ServerWebExchange exchange) {
        return conflictOnField(exchange, "siteEvaluationId", "siteEvaluation.notChangeable");
    }

    @ResponseStatus(CONFLICT)
    @ExceptionHandler(QuoteRequestAlreadyHandledException.class)
    public ValidationErrorInfo handleQuoteRequestAlreadyHandled(ServerWebExchange exchange) {
        return conflictOnField(exchange, "quoteRequestId", "siteEvaluation.quoteRequest.notNew");
    }

    @ResponseStatus(SERVICE_UNAVAILABLE)
    @ExceptionHandler(SubcontractorEmailCheckUnavailableException.class)
    public HttpErrorInfo handleSubcontractorEmailCheckUnavailable(ServerWebExchange exchange) {
        String code = "subcontractor.email.checkUnavailable";
        return new HttpErrorInfo(SERVICE_UNAVAILABLE, exchange.getRequest().getPath().value(),
                translate(code, localeOf(exchange)), code);
    }

    @ResponseStatus(FORBIDDEN)
    @ExceptionHandler(SubcontractorAccountLinkDeniedException.class)
    public HttpErrorInfo handleSubcontractorAccountLinkDenied(ServerWebExchange exchange) {
        return new HttpErrorInfo(FORBIDDEN, exchange.getRequest().getPath().value(),
                translate("subcontractor.account.linkDenied", localeOf(exchange)));
    }

    @ResponseStatus(SERVICE_UNAVAILABLE)
    @ExceptionHandler(SubcontractorAccountCheckUnavailableException.class)
    public HttpErrorInfo handleSubcontractorAccountCheckUnavailable(ServerWebExchange exchange) {
        return new HttpErrorInfo(SERVICE_UNAVAILABLE, exchange.getRequest().getPath().value(),
                translate("subcontractor.account.checkUnavailable", localeOf(exchange)));
    }

    // US-18: a quote the Client cannot open or approve. The status and the message come from the reason.
    @ExceptionHandler(ClientQuoteException.class)
    public ResponseEntity<HttpErrorInfo> handleClientQuote(ServerWebExchange exchange, ClientQuoteException ex) {
        var reason = ex.reason();
        return ResponseEntity.status(reason.status()).body(new HttpErrorInfo(reason.status(),
                exchange.getRequest().getPath().value(), translate(reason.messageKey(), localeOf(exchange)),
                reason.messageKey()));
    }

    // Missing or invalid fields: 400 with the list of invalid fields and one message for each
    @ResponseStatus(BAD_REQUEST)
    @ExceptionHandler(RequestValidationException.class)
    public ValidationErrorInfo handleRequestValidation(ServerWebExchange exchange, RequestValidationException ex) {
        Locale locale = localeOf(exchange);

        List<ValidationErrorInfo.FieldValidationError> errors = new ArrayList<>();
        ex.getMessageKeyByField().forEach((field, messageKey) ->
                errors.add(new ValidationErrorInfo.FieldValidationError(field, translate(messageKey, locale))));

        return new ValidationErrorInfo(
                BAD_REQUEST,
                exchange.getRequest().getPath().value(),
                translate("quoteRequest.body.invalid", locale),
                errors);
    }

    @ResponseStatus(BAD_REQUEST)
    @ExceptionHandler(WebExchangeBindException.class)
    public ValidationErrorInfo handleFieldValidation(ServerWebExchange exchange, WebExchangeBindException ex) {
        Locale locale = localeOf(exchange);
        var errors = new LinkedHashMap<String, ValidationErrorInfo.FieldValidationError>();
        ex.getFieldErrors().forEach(error -> {
            String code = error.getDefaultMessage();
            errors.putIfAbsent(error.getField(), new ValidationErrorInfo.FieldValidationError(
                    error.getField(), translate(code, locale), code));
        });
        return new ValidationErrorInfo(
                BAD_REQUEST,
                exchange.getRequest().getPath().value(),
                translate("quoteRequest.body.invalid", locale),
                List.copyOf(errors.values()));
    }

    // Body missing, not valid JSON, or a value that does not exist (for example a project type "HOUSE")
    @ResponseStatus(BAD_REQUEST)
    @ExceptionHandler(ServerWebInputException.class)
    public HttpErrorInfo handleUnreadableBody(ServerWebExchange exchange, ServerWebInputException ex) {
        return new HttpErrorInfo(
                BAD_REQUEST,
                exchange.getRequest().getPath().value(),
                translate("quoteRequest.body.invalid", localeOf(exchange)));
    }

    @ResponseStatus(SERVICE_UNAVAILABLE)
    @ExceptionHandler(AddressAutocompleteException.class)
    public HttpErrorInfo handleAddressAutocompleteException(
            ServerHttpRequest request, Exception ex){
        return createHttpErrorInfo(SERVICE_UNAVAILABLE, request, ex);
    }


    private ValidationErrorInfo conflictOnField(ServerWebExchange exchange, String field, String code) {
        String message = translate(code, localeOf(exchange));
        return new ValidationErrorInfo(CONFLICT, exchange.getRequest().getPath().value(), message,
                List.of(new ValidationErrorInfo.FieldValidationError(field, message, code)));
    }

    private Locale localeOf(ServerWebExchange exchange) {
        Locale locale = exchange.getLocaleContext().getLocale();
        return locale != null ? locale : Locale.FRENCH;
    }

    private String translate(String messageKey, Locale locale) {
        return messageSource.getMessage(messageKey, null, messageKey, locale);
    }

    private HttpErrorInfo createHttpErrorInfo(HttpStatus httpStatus, ServerHttpRequest request, Exception ex) {
        final String path = request.getPath().value();
        final String message = ex.getMessage();

        return new HttpErrorInfo(httpStatus, path, message);
    }}
