CREATE TABLE assistant_synced_documents (
    document_id text PRIMARY KEY,
    digest text NOT NULL,
    synced_at timestamptz NOT NULL
);

CREATE TABLE assistant_synced_entitlements (
    user_id uuid NOT NULL,
    audience_key text NOT NULL,
    valid_to date,
    synced_at timestamptz NOT NULL,
    PRIMARY KEY (user_id, audience_key)
);
