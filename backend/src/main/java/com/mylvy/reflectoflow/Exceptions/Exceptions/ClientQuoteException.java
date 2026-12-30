package com.mylvy.reflectoflow.Exceptions.Exceptions;

import org.springframework.http.HttpStatus;

// US-18: why a Client cannot open or approve a quote. Each reason has its HTTP status and its message key
// (messages.properties), so the page can tell the Client what to do.
public final class ClientQuoteException extends RuntimeException {

    public enum Reason {
        // AC 6: the quote belongs to another Client
        ACCESS_DENIED(HttpStatus.FORBIDDEN, "clientQuote.accessDenied"),
        // AC 3: the quote expired before the approval
        EXPIRED(HttpStatus.GONE, "clientQuote.expired"),
        // AC 4: the quote was already answered or withdrawn
        NOT_OPEN(HttpStatus.CONFLICT, "clientQuote.notOpen"),
        // AC 5: the installation job, or the account check, cannot be done right now
        TRY_LATER(HttpStatus.SERVICE_UNAVAILABLE, "clientQuote.tryLater"),
        // US-11: "My requests" cannot be loaded because the account's emails cannot be checked
        REQUESTS_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "clientRequests.tryLater");

        private final HttpStatus status;
        private final String messageKey;

        Reason(HttpStatus status, String messageKey) {
            this.status = status;
            this.messageKey = messageKey;
        }

        public HttpStatus status() {
            return status;
        }

        public String messageKey() {
            return messageKey;
        }
    }

    private final Reason reason;

    public ClientQuoteException(Reason reason) {
        super(reason.messageKey());
        this.reason = reason;
    }

    public Reason reason() {
        return reason;
    }
}
