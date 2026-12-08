-- Normalize older rows before requiring the same format for future writes.
WITH whitespace AS (
    SELECT '[[:space:]\u00A0\u1680\u2000-\u200A\u2028\u2029\u202F\u205F\u3000\uFEFF]+' AS pattern
)
UPDATE subcontractors
SET email = LOWER(REGEXP_REPLACE(email, '^' || pattern || '|' || pattern || '$', '', 'g') COLLATE "C")
FROM whitespace;

-- The existing unique constraint now compares canonical email addresses.
ALTER TABLE subcontractors ADD CONSTRAINT subcontractors_email_normalized
    CHECK (email = LOWER(email COLLATE "C") AND email COLLATE "C" ~ '^[!-~]+$');
