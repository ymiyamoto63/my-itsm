ALTER TABLE api_tokens
    ADD COLUMN scope      text        NOT NULL DEFAULT 'EVERY_API',
    ADD COLUMN expires_at timestamptz NOT NULL DEFAULT now() + interval '90 days',
    ADD CONSTRAINT api_tokens_scope_is_known CHECK (scope IN ('EVERY_API', 'MCP_TOOLS'));

ALTER TABLE api_tokens ALTER COLUMN scope DROP DEFAULT, ALTER COLUMN expires_at DROP DEFAULT;
