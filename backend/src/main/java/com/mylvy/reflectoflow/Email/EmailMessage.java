package com.mylvy.reflectoflow.Email;

// One plain-text email
public record EmailMessage(String to, String subject, String text) {
}
