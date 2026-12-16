-- US-28 (RFS-26): when a quote was sent to the Client, and until when it is valid.
-- Both stay empty while the quote is a draft. US-17 (RFS-56) fills them when it sends the quote.
ALTER TABLE quotes ADD COLUMN sent_at TIMESTAMP WITH TIME ZONE;
ALTER TABLE quotes ADD COLUMN expires_at TIMESTAMP WITH TIME ZONE;

-- A sent quote always has both dates, and it expires after it was sent
ALTER TABLE quotes ADD CONSTRAINT quotes_sent_dates
    CHECK (status <> 'SENT' OR (sent_at IS NOT NULL AND expires_at > sent_at));
