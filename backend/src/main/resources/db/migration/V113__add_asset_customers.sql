ALTER TABLE assets
    ADD COLUMN company_id uuid REFERENCES customer_companies (id) ON DELETE CASCADE,
    ADD COLUMN organization_id uuid REFERENCES organizations (id) ON DELETE CASCADE,
    ADD CONSTRAINT assets_customer_is_one CHECK (num_nonnulls(company_id, organization_id) <= 1);

CREATE INDEX assets_company ON assets (company_id);
CREATE INDEX assets_organization ON assets (organization_id);

DROP INDEX assets_type_name_key;
CREATE UNIQUE INDEX assets_type_customer_name_key
    ON assets (type_id, COALESCE(company_id, organization_id), lower(name)) NULLS NOT DISTINCT;
