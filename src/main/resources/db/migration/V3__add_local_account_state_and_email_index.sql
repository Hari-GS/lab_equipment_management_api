ALTER TABLE users
    ADD COLUMN enabled BOOLEAN NOT NULL DEFAULT TRUE,
    ADD COLUMN account_locked BOOLEAN NOT NULL DEFAULT FALSE;

-- Normalize existing values before enforcing case-insensitive uniqueness.
UPDATE users
SET email = LOWER(BTRIM(email));

CREATE UNIQUE INDEX uk_users_email_normalized
    ON users (LOWER(email));