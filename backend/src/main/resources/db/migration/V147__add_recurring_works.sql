CREATE TABLE recurring_works (
    id uuid PRIMARY KEY,
    service_id uuid NOT NULL REFERENCES services (id) ON DELETE CASCADE,
    request_type_id uuid NOT NULL REFERENCES request_types (id) ON DELETE CASCADE,
    summary text NOT NULL,
    details text NOT NULL DEFAULT '',
    reporter_id uuid NOT NULL REFERENCES users (id),
    priority text NOT NULL,
    frequency text NOT NULL,
    weekday text,
    month_day smallint,
    interval_months smallint NOT NULL DEFAULT 1,
    time_of_day time NOT NULL,
    starts_on date NOT NULL,
    ends_on date,
    holiday_policy text NOT NULL,
    enabled boolean NOT NULL DEFAULT true,
    next_run_at timestamptz,
    CONSTRAINT recurring_works_summary_fits CHECK (char_length(summary) BETWEEN 1 AND 255),
    CONSTRAINT recurring_works_details_fit CHECK (char_length(details) <= 10000),
    CONSTRAINT recurring_works_priority_is_known CHECK (priority IN ('HIGHEST', 'HIGH', 'MEDIUM', 'LOW', 'LOWEST')),
    CONSTRAINT recurring_works_frequency_is_known CHECK (frequency IN ('DAILY', 'WEEKLY', 'MONTHLY')),
    CONSTRAINT recurring_works_weekday_is_known CHECK (weekday IN ('MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY')),
    CONSTRAINT recurring_works_weekday_only_weekly CHECK ((frequency = 'WEEKLY') = (weekday IS NOT NULL)),
    CONSTRAINT recurring_works_month_day_only_monthly CHECK ((frequency = 'MONTHLY') = (month_day IS NOT NULL)),
    CONSTRAINT recurring_works_month_day_fits CHECK (month_day BETWEEN 1 AND 31),
    CONSTRAINT recurring_works_interval_fits CHECK (interval_months BETWEEN 1 AND 12),
    CONSTRAINT recurring_works_ends_after_start CHECK (ends_on >= starts_on),
    CONSTRAINT recurring_works_holiday_policy_is_known CHECK (holiday_policy IN ('KEEP', 'SKIP', 'BEFORE', 'AFTER'))
);

CREATE INDEX recurring_works_service_id_idx ON recurring_works (service_id);
CREATE INDEX recurring_works_request_type_id_idx ON recurring_works (request_type_id);
CREATE INDEX recurring_works_reporter_id_idx ON recurring_works (reporter_id);
CREATE INDEX recurring_works_next_run_at_idx ON recurring_works (next_run_at) WHERE enabled;

ALTER TABLE audit_entries
    DROP CONSTRAINT audit_entries_action_is_known,
    ADD CONSTRAINT audit_entries_action_is_known CHECK (action IN (
    'USER_INVITED', 'ACCOUNT_CHANGED', 'SIGN_UP_CHANGED', 'ASSISTANT_CHANGED', 'SERVICE_DESK_RENAMED', 'BRAND_COLOR_CHANGED',
    'LOGO_CHANGED', 'LOGO_REMOVED', 'CUSTOMER_COMPANY_CREATED', 'CUSTOMER_COMPANY_RENAMED',
    'CUSTOMER_COMPANY_DELETED', 'DEPARTMENT_CREATED', 'DEPARTMENT_CHANGED', 'DEPARTMENT_DELETED',
    'DEPARTMENT_DOCUMENT_ADDED', 'DEPARTMENT_DOCUMENT_DELETED',
    'ORGANIZATION_CREATED', 'ORGANIZATION_RENAMED', 'ORGANIZATION_DELETED', 'ORGANIZATION_MOVED',
    'ORGANIZATION_MEMBER_ADDED', 'ORGANIZATION_MEMBER_REMOVED', 'SERVICE_CREATED',
    'SERVICE_DETAILS_CHANGED', 'PORTAL_CHANGED', 'CALENDAR_CHANGED', 'REQUEST_TYPE_CREATED',
    'REQUEST_TYPE_CHANGED', 'REQUEST_TYPE_DELETED', 'EMAIL_CHANNEL_CHANGED',
    'EMAIL_CHANNEL_DELETED', 'WEBHOOK_CREATED', 'WEBHOOK_DELETED', 'ON_CALL_CHANGED',
    'ON_CALL_DELETED', 'ALERT_INTEGRATION_CREATED', 'ALERT_INTEGRATION_DELETED',
    'ESCALATION_CHANGED', 'TEAM_CREATED', 'TEAM_CHANGED', 'TEAM_DELETED', 'STAFF_FIELDS_CHANGED',
    'SLA_METRICS_CHANGED', 'WORKFLOW_CHANGED', 'SLA_GOALS_CHANGED', 'CUSTOMER_NOTICE_CHANGED',
    'CUSTOMER_NOTICE_RESET', 'AUTOMATION_RULE_CREATED', 'AUTOMATION_RULE_CHANGED',
    'AUTOMATION_RULE_DELETED', 'ASSET_TYPE_CREATED', 'ASSET_TYPE_CHANGED', 'ASSET_TYPE_DELETED',
    'ANNOUNCEMENT_CREATED', 'ANNOUNCEMENT_CHANGED', 'ANNOUNCEMENT_DELETED', 'ANNOUNCEMENT_NOTIFIED',
    'SERVICE_CHANGED', 'CONTRACT_CREATED', 'CONTRACT_CHANGED', 'CONTRACT_DELETED', 'PAST_REQUESTS_IMPORTED',
    'MONTHLY_REPORT_CHANGED', 'CHANGE_FREEZE_ADDED', 'CHANGE_FREEZE_REMOVED', 'MAINTENANCE_WINDOWS_CHANGED',
    'RETENTION_CHANGED', 'LEGAL_HOLD_PLACED', 'LEGAL_HOLD_LIFTED', 'DATA_PURGED', 'VENDOR_ADDED', 'VENDOR_CHANGED', 'VENDOR_REMOVED',
    'RECURRING_WORK_ADDED', 'RECURRING_WORK_CHANGED', 'RECURRING_WORK_REMOVED'
    ));
