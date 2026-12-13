CREATE TABLE outgoing_webhooks (
    id uuid DEFAULT uuidv7() NOT NULL,
    rule_id uuid NOT NULL,
    request_id uuid NOT NULL,
    url text NOT NULL,
    payload text NOT NULL,
    attempts integer NOT NULL,
    next_attempt_at timestamp with time zone NOT NULL,
    given_up_at timestamp with time zone,
    CONSTRAINT outgoing_webhooks_pkey PRIMARY KEY (id),
    CONSTRAINT outgoing_webhooks_rule_id_fkey FOREIGN KEY (rule_id) REFERENCES automation_rules(id) ON DELETE CASCADE,
    CONSTRAINT outgoing_webhooks_request_id_fkey FOREIGN KEY (request_id) REFERENCES service_requests(id) ON DELETE CASCADE
);
CREATE INDEX outgoing_webhooks_due_idx ON outgoing_webhooks (next_attempt_at) WHERE (given_up_at IS NULL);
CREATE INDEX outgoing_webhooks_rule_id_idx ON outgoing_webhooks (rule_id);
CREATE INDEX outgoing_webhooks_request_id_idx ON outgoing_webhooks (request_id);
