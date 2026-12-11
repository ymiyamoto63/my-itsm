CREATE TABLE outgoing_mails (
    id              uuid PRIMARY KEY DEFAULT uuidv7(),
    recipient       text        NOT NULL,
    reply_to        text,
    subject         text        NOT NULL,
    body            text        NOT NULL,
    attempts        integer     NOT NULL,
    next_attempt_at timestamptz NOT NULL,
    given_up_at     timestamptz
);

CREATE INDEX outgoing_mails_due_idx ON outgoing_mails (next_attempt_at) WHERE given_up_at IS NULL;
