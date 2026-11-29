CREATE TABLE asset_types (
    id         uuid        PRIMARY KEY DEFAULT uuidv7(),
    name       text        NOT NULL,
    attributes text[]      NOT NULL DEFAULT '{}',
    created_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT asset_types_attributes_are_few CHECK (cardinality(attributes) <= 20)
);

CREATE UNIQUE INDEX asset_types_name_key ON asset_types (lower(name));

CREATE TABLE assets (
    id         uuid        PRIMARY KEY DEFAULT uuidv7(),
    type_id    uuid        NOT NULL REFERENCES asset_types (id),
    name       text        NOT NULL,
    owner_id   uuid        REFERENCES users (id) ON DELETE SET NULL,
    attributes jsonb       NOT NULL DEFAULT '[]',
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT assets_attributes_is_array CHECK (jsonb_typeof(attributes) = 'array')
);

CREATE UNIQUE INDEX assets_type_name_key ON assets (type_id, lower(name));
CREATE INDEX assets_owner ON assets (owner_id);

CREATE TABLE request_assets (
    request_id uuid NOT NULL REFERENCES service_requests (id) ON DELETE CASCADE,
    asset_id   uuid NOT NULL REFERENCES assets (id) ON DELETE CASCADE,
    PRIMARY KEY (request_id, asset_id)
);

CREATE INDEX request_assets_asset ON request_assets (asset_id);
