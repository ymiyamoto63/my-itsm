CREATE TABLE service_files (
    id                  uuid        PRIMARY KEY,
    service_id          uuid        NOT NULL REFERENCES services (id) ON DELETE CASCADE,
    title               text        NOT NULL CHECK (length(title) BETWEEN 1 AND 200),
    file_name           text        NOT NULL,
    content_type        text        NOT NULL,
    size                integer     NOT NULL CHECK (size > 0),
    content             bytea       NOT NULL,
    audience            text        NOT NULL,
    state               text        NOT NULL,
    approval_request_id uuid        REFERENCES service_requests (id) ON DELETE SET NULL,
    uploader_id         uuid        NOT NULL REFERENCES users (id),
    uploaded_at         timestamptz NOT NULL DEFAULT clock_timestamp(),
    expires_at          timestamptz,
    CONSTRAINT service_files_audience_is_known CHECK (audience IN ('PUBLIC', 'CONTRACTED', 'CUSTOMERS', 'STAFF')),
    CONSTRAINT service_files_state_is_known CHECK (state IN ('AWAITING_APPROVAL', 'PUBLISHED', 'DECLINED'))
);

CREATE INDEX service_files_service_id_idx ON service_files (service_id);
CREATE INDEX service_files_approval_request_id_idx ON service_files (approval_request_id);
CREATE INDEX service_files_uploader_id_idx ON service_files (uploader_id);

CREATE TABLE service_file_customers (
    file_id         uuid NOT NULL REFERENCES service_files (id) ON DELETE CASCADE,
    company_id      uuid REFERENCES customer_companies (id) ON DELETE CASCADE,
    organization_id uuid REFERENCES organizations (id) ON DELETE CASCADE,
    CONSTRAINT service_file_customers_customer_is_one CHECK (num_nonnulls(company_id, organization_id) = 1)
);

CREATE UNIQUE INDEX service_file_customers_key
    ON service_file_customers (file_id, COALESCE(company_id, organization_id));
CREATE INDEX service_file_customers_company ON service_file_customers (company_id);
CREATE INDEX service_file_customers_organization ON service_file_customers (organization_id);
