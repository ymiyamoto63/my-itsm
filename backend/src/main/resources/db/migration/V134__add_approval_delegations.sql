CREATE TABLE approval_delegations (
    user_id     uuid PRIMARY KEY REFERENCES users (id) ON DELETE CASCADE,
    delegate_id uuid NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT approval_delegations_not_to_oneself CHECK (delegate_id <> user_id)
);

CREATE INDEX approval_delegations_delegate ON approval_delegations (delegate_id);
