ALTER TABLE tenants ADD COLUMN status text NOT NULL DEFAULT 'ACTIVE';
ALTER TABLE tenants ADD CONSTRAINT tenants_status_is_known CHECK (status IN ('ACTIVE', 'SUSPENDED'));
ALTER TABLE tenants ADD COLUMN created_at timestamptz NOT NULL DEFAULT now();

CREATE TABLE operators (
    id            uuid PRIMARY KEY DEFAULT uuidv7(),
    email         text NOT NULL,
    display_name  text NOT NULL,
    password_hash text NOT NULL,
    CONSTRAINT operators_email_is_lower_case CHECK (email = lower(email))
);
CREATE UNIQUE INDEX operators_email_key ON operators (email);

CREATE FUNCTION create_tenant(slug text) RETURNS uuid
LANGUAGE sql SECURITY DEFINER SET search_path = public AS $$
    INSERT INTO tenants (slug) VALUES (slug) ON CONFLICT DO NOTHING RETURNING id
$$;

CREATE FUNCTION set_tenant_status(tenant uuid, new_status text) RETURNS boolean
LANGUAGE sql SECURITY DEFINER SET search_path = public AS $$
    WITH changed AS (UPDATE tenants SET status = new_status WHERE id = tenant RETURNING 1)
    SELECT EXISTS (SELECT 1 FROM changed)
$$;

REVOKE ALL ON FUNCTION create_tenant(text) FROM PUBLIC;
REVOKE ALL ON FUNCTION set_tenant_status(uuid, text) FROM PUBLIC;
