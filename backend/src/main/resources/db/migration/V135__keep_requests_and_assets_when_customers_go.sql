ALTER TABLE service_requests
    DROP CONSTRAINT service_requests_contract_id_fkey,
    ADD CONSTRAINT service_requests_contract_id_fkey FOREIGN KEY (contract_id) REFERENCES contracts (id),
    DROP CONSTRAINT service_requests_plan_id_fkey,
    ADD CONSTRAINT service_requests_plan_id_fkey FOREIGN KEY (plan_id) REFERENCES service_plans (id);

ALTER TABLE assets
    DROP CONSTRAINT assets_company_id_fkey,
    ADD CONSTRAINT assets_company_id_fkey FOREIGN KEY (company_id) REFERENCES customer_companies (id),
    DROP CONSTRAINT assets_organization_id_fkey,
    ADD CONSTRAINT assets_organization_id_fkey FOREIGN KEY (organization_id) REFERENCES organizations (id);
