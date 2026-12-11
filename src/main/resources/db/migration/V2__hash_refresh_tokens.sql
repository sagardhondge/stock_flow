-- Store refresh token hashes so a database read does not expose usable tokens.
ALTER TABLE refresh_tokens
    ADD COLUMN token_hash CHAR(64) NULL;

UPDATE refresh_tokens
SET token_hash = SHA2(token, 256), token = NULL
WHERE token IS NOT NULL;

ALTER TABLE refresh_tokens
    MODIFY COLUMN token_hash CHAR(64) NOT NULL,
    MODIFY COLUMN token VARCHAR(512) NULL;

CREATE UNIQUE INDEX uk_refresh_tokens_token_hash ON refresh_tokens (token_hash);
