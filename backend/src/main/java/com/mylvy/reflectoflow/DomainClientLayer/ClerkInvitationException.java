package com.mylvy.reflectoflow.DomainClientLayer;

final class ClerkInvitationException extends RuntimeException {
    private final boolean temporaryFailure;

    ClerkInvitationException(String message, boolean temporaryFailure) {
        super(message);
        this.temporaryFailure = temporaryFailure;
    }

    ClerkInvitationException(String message, Throwable cause) {
        super(message, cause);
        this.temporaryFailure = true;
    }

    boolean isTemporaryFailure() {
        return temporaryFailure;
    }
}
