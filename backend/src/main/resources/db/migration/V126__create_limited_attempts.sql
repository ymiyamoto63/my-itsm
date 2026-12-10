CREATE TABLE limited_attempts (
    id             uuid        PRIMARY KEY DEFAULT uuidv7(),
    kind           text        NOT NULL,
    account        text        NOT NULL,
    client_address text        NOT NULL,
    attempted_at   timestamptz NOT NULL,
    CONSTRAINT limited_attempts_kind_is_known CHECK (kind IN ('SIGN_IN_FAILURE', 'PASSWORD_RESET', 'SIGN_UP'))
);

CREATE INDEX limited_attempts_account ON limited_attempts (kind, account, attempted_at);
CREATE INDEX limited_attempts_client_address ON limited_attempts (kind, client_address, attempted_at);
CREATE INDEX limited_attempts_attempted_at ON limited_attempts (attempted_at);
