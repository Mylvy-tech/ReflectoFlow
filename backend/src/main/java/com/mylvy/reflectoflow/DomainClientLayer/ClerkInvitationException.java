package com.mylvy.reflectoflow.DomainClientLayer;

final class ClerkInvitationException extends RuntimeException {
    private final boolean temporaryFailure;

    private ClerkInvitationException(String message, boolean temporaryFailure, Throwable cause) {
        super(message, cause);
        this.temporaryFailure = temporaryFailure;
    }

    static ClerkInvitationException permanent(String message) {
        return new ClerkInvitationException(message, false, null);
    }

    static ClerkInvitationException temporary(String message) {
        return temporary(message, null);
    }

    static ClerkInvitationException temporary(String message, Throwable cause) {
        return new ClerkInvitationException(message, true, cause);
    }

    boolean isTemporaryFailure() {
        return temporaryFailure;
    }
}
