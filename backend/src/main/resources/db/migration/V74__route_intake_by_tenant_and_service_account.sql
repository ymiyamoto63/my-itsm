DROP INDEX project_email_channels_address_key;
CREATE UNIQUE INDEX project_email_channels_address_key ON project_email_channels (tenant_id, address);

ALTER TABLE alert_integrations ADD COLUMN target_service_account_id uuid;
UPDATE alert_integrations i SET target_service_account_id = s.id
FROM service_accounts s
WHERE s.tenant_id = i.tenant_id AND s.is_default;
ALTER TABLE alert_integrations ALTER COLUMN target_service_account_id SET NOT NULL;
ALTER TABLE alert_integrations ADD CONSTRAINT alert_integrations_target_service_account_id_fkey
    FOREIGN KEY (target_service_account_id, tenant_id) REFERENCES service_accounts (id, tenant_id);
CREATE INDEX alert_integrations_target_service_account_id_idx
    ON alert_integrations (target_service_account_id, tenant_id);
