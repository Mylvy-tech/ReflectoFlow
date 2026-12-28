-- Support the availability lookup for appointments ending after the requested start.
CREATE INDEX idx_appointments_ends_at_starts_at ON appointments (ends_at, starts_at);
