UPDATE service_requests SET plan_id = NULL;
DELETE FROM contracts;
DELETE FROM service_plans;
DELETE FROM service_options;
DELETE FROM request_services;
DELETE FROM service_assets;

DROP TABLE request_intake_services;

ALTER TABLE support_desks
    ADD COLUMN tier text NOT NULL DEFAULT 'TIER_3'
        CONSTRAINT support_desks_tier_is_known CHECK (tier IN ('TIER_1', 'TIER_2', 'TIER_3', 'TIER_4')),
    DROP COLUMN portal_access;

DO $$
DECLARE
    item record;
BEGIN
    FOR item IN
        SELECT conrelid::regclass AS owner, conname AS name
        FROM pg_constraint
        WHERE confrelid = 'services'::regclass AND contype = 'f'
    LOOP
        EXECUTE format('ALTER TABLE %s DROP CONSTRAINT %I', item.owner, item.name);
    END LOOP;
END
$$;

ALTER TABLE service_plans
    ADD CONSTRAINT service_plans_service_id_fkey FOREIGN KEY (service_id) REFERENCES support_desks (id) ON DELETE CASCADE;
ALTER TABLE service_options
    ADD CONSTRAINT service_options_service_id_fkey FOREIGN KEY (service_id) REFERENCES support_desks (id) ON DELETE CASCADE;
ALTER TABLE contracts
    ADD CONSTRAINT contracts_service_id_fkey FOREIGN KEY (service_id) REFERENCES support_desks (id) ON DELETE CASCADE;
ALTER TABLE request_services
    ADD CONSTRAINT request_services_service_id_fkey FOREIGN KEY (service_id) REFERENCES support_desks (id) ON DELETE CASCADE;
ALTER TABLE service_assets
    ADD CONSTRAINT service_assets_service_id_fkey FOREIGN KEY (service_id) REFERENCES support_desks (id) ON DELETE CASCADE;

DELETE FROM request_type_services WHERE option_id IS NULL;
ALTER TABLE request_type_services DROP COLUMN service_id;
ALTER TABLE request_type_services ALTER COLUMN option_id SET NOT NULL;
ALTER TABLE request_type_services RENAME TO request_type_options;
ALTER INDEX request_type_services_option RENAME TO request_type_options_option;
ALTER TABLE request_type_options RENAME CONSTRAINT request_type_services_pkey TO request_type_options_pkey;

ALTER TABLE service_requests ADD COLUMN contract_id uuid REFERENCES contracts (id) ON DELETE SET NULL;
CREATE INDEX service_requests_contract ON service_requests (contract_id);

DROP TABLE services;

INSERT INTO service_plans (service_id, name, description, position)
SELECT id, '標準', '', 0 FROM support_desks;

DELETE FROM audit_entries WHERE action IN ('PORTAL_ACCESS_CHANGED', 'SERVICE_CREATED', 'SERVICE_DELETED');
ALTER TABLE audit_entries
    DROP CONSTRAINT audit_entries_action_is_known,
    ADD CONSTRAINT audit_entries_action_is_known CHECK (action IN (
    'USER_INVITED', 'ACCOUNT_CHANGED', 'SIGN_UP_CHANGED', 'SERVICE_DESK_RENAMED', 'LOGO_CHANGED',
    'LOGO_REMOVED', 'CUSTOMER_COMPANY_CREATED', 'CUSTOMER_COMPANY_RENAMED',
    'CUSTOMER_COMPANY_DELETED', 'DEPARTMENT_CREATED', 'DEPARTMENT_CHANGED', 'DEPARTMENT_DELETED',
    'ORGANIZATION_CREATED', 'ORGANIZATION_RENAMED', 'ORGANIZATION_DELETED', 'ORGANIZATION_MOVED',
    'ORGANIZATION_MEMBER_ADDED', 'ORGANIZATION_MEMBER_REMOVED', 'SUPPORT_DESK_CREATED',
    'SUPPORT_DESK_DETAILS_CHANGED', 'PORTAL_CHANGED', 'CALENDAR_CHANGED', 'REQUEST_TYPE_CREATED',
    'REQUEST_TYPE_CHANGED', 'REQUEST_TYPE_DELETED', 'EMAIL_CHANNEL_CHANGED',
    'EMAIL_CHANNEL_DELETED', 'WEBHOOK_CREATED', 'WEBHOOK_DELETED', 'ON_CALL_CHANGED',
    'ON_CALL_DELETED', 'ALERT_INTEGRATION_CREATED', 'ALERT_INTEGRATION_DELETED',
    'ESCALATION_CHANGED', 'TEAM_CREATED', 'TEAM_CHANGED', 'TEAM_DELETED', 'STAFF_FIELDS_CHANGED',
    'SLA_METRICS_CHANGED', 'WORKFLOW_CHANGED', 'SLA_GOALS_CHANGED', 'CUSTOMER_NOTICE_CHANGED',
    'CUSTOMER_NOTICE_RESET', 'AUTOMATION_RULE_CREATED', 'AUTOMATION_RULE_CHANGED',
    'AUTOMATION_RULE_DELETED', 'ASSET_TYPE_CREATED', 'ASSET_TYPE_CHANGED', 'ASSET_TYPE_DELETED',
    'ANNOUNCEMENT_CREATED', 'ANNOUNCEMENT_CHANGED', 'ANNOUNCEMENT_DELETED', 'SERVICE_CHANGED',
    'CONTRACT_CREATED', 'CONTRACT_CHANGED', 'CONTRACT_DELETED'
    ));
