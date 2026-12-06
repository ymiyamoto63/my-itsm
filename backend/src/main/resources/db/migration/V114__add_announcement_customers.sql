CREATE TABLE announcement_customers (
    announcement_id uuid NOT NULL REFERENCES announcements (id) ON DELETE CASCADE,
    company_id      uuid REFERENCES customer_companies (id) ON DELETE CASCADE,
    organization_id uuid REFERENCES organizations (id) ON DELETE CASCADE,
    CONSTRAINT announcement_customers_customer_is_one CHECK (num_nonnulls(company_id, organization_id) = 1)
);

CREATE UNIQUE INDEX announcement_customers_key
    ON announcement_customers (announcement_id, COALESCE(company_id, organization_id));
CREATE INDEX announcement_customers_company ON announcement_customers (company_id);
CREATE INDEX announcement_customers_organization ON announcement_customers (organization_id);
