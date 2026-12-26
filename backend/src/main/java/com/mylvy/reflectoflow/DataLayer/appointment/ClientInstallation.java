package com.mylvy.reflectoflow.DataLayer.appointment;

import java.time.Instant;

// A job awaiting its first booking has no appointment times yet.
public record ClientInstallation(int quoteId, String street, String city, Instant startsAt, Instant endsAt) {}
