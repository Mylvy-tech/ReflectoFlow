package com.mylvy.reflectoflow.Email;

import reactor.core.publisher.Mono;

// Sends an email. The Mono completes when the email is accepted, or fails with an error.
// Tests replace this interface with a mock, so no test sends a real email.
public interface EmailSender {
    Mono<Void> send(EmailMessage message);
}
