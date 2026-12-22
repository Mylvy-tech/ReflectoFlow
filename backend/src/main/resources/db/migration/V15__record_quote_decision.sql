-- US-18 (RFS-19): a Client approves a sent quote, and an expired quote is marked EXPIRED.
-- V9 created the status CHECK without a name, so its name differs between PostgreSQL and the H2 test
-- database. Rebuilding the column (rename, add the new one, copy, drop the old one) removes that CHECK
-- the same way on both.
ALTER TABLE quotes DROP CONSTRAINT quotes_sent_dates;
ALTER TABLE quotes RENAME COLUMN status TO previous_status;
ALTER TABLE quotes ADD COLUMN status VARCHAR(20) DEFAULT 'DRAFT' NOT NULL
    CHECK (status IN ('DRAFT', 'REVIEWED', 'SENT', 'ACCEPTED', 'EXPIRED'));
-- Every row has a status (NOT NULL since V9), so the WHERE copies them all
UPDATE quotes SET status = previous_status WHERE previous_status IS NOT NULL;
ALTER TABLE quotes DROP COLUMN previous_status;

-- When the Client answered the quote (AC 1)
ALTER TABLE quotes ADD COLUMN responded_at TIMESTAMP WITH TIME ZONE;

-- A quote that was sent (and later accepted or expired) keeps its sent and expiry dates (V11)
ALTER TABLE quotes ADD CONSTRAINT quotes_sent_dates
    CHECK (status NOT IN ('SENT', 'ACCEPTED', 'EXPIRED') OR (sent_at IS NOT NULL AND expires_at > sent_at));

-- Only an accepted quote has an answer date
ALTER TABLE quotes ADD CONSTRAINT quotes_accepted_date
    CHECK ((status = 'ACCEPTED') = (responded_at IS NOT NULL));
