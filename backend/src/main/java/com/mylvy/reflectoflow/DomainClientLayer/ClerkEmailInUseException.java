package com.mylvy.reflectoflow.DomainClientLayer;

public final class ClerkEmailInUseException extends RuntimeException {
    public ClerkEmailInUseException() {
        super("Clerk already has an account or pending invitation for the email");
    }
}
