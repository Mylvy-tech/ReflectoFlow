package com.mylvy.reflectoflow.Email;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import reactor.core.publisher.Mono;

// Used when RESEND_API_KEY is empty (local work, CI): writes the email to the log instead of sending it.
// Locally, you can copy the tracking link from the log.
public class LoggingEmailSender implements EmailSender {

    private static final Logger log = LoggerFactory.getLogger(LoggingEmailSender.class);

    @Override
    public Mono<Void> send(EmailMessage message) {
        return Mono.fromRunnable(() -> log.info(
                "RESEND_API_KEY is empty, so this email is logged and not sent.\nTo: {}\nSubject: {}\n\n{}",
                message.to(), message.subject(), message.text()));
    }
}
