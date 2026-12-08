package com.mylvy.reflectoflow.Exceptions.Exceptions;

public final class ClerkInvitationException extends RuntimeException {
    private final boolean temporaryFailure;

    private ClerkInvitationException(String message, boolean temporaryFailure, Throwable cause) {
        super(message, cause);
        this.temporaryFailure = temporaryFailure;
    }

    public static ClerkInvitationException permanent(String message) {
        return new ClerkInvitationException(message, false, null);
    }

    public static ClerkInvitationException temporary(String message) {
        return temporary(message, null);
    }

    public static ClerkInvitationException temporary(String message, Throwable cause) {
        return new ClerkInvitationException(message, true, cause);
    }

    public boolean isTemporaryFailure() {
        return temporaryFailure;
    }
}
