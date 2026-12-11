CREATE TABLE request_mail_copies (
    request_id uuid        NOT NULL REFERENCES service_requests (id) ON DELETE CASCADE,
    email      text        NOT NULL,
    added_at   timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (request_id, email),
    CONSTRAINT request_mail_copies_email_is_lowercase CHECK (email = lower(email))
);

ALTER TABLE request_activity ADD COLUMN mail_copy text;
ALTER TABLE request_activity DROP CONSTRAINT request_activity_has_one_actor;
ALTER TABLE request_activity
    ADD CONSTRAINT request_activity_has_one_actor CHECK (num_nonnulls(actor_id, rule_name, mail_copy) = 1);
