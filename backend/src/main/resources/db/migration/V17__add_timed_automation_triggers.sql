ALTER TABLE automation_rules DROP CONSTRAINT automation_rules_fires_on_is_known;
ALTER TABLE automation_rules
    ADD CONSTRAINT automation_rules_fires_on_is_known
        CHECK (fires_on IN ('REQUEST_CREATED', 'STATUS_CHANGED', 'CUSTOMER_REPLIED', 'REQUEST_IDLE', 'SLA_NEARLY_BREACHED'));
ALTER TABLE automation_rules ADD COLUMN wait_minutes integer;
ALTER TABLE automation_rules
    ADD CONSTRAINT automation_rules_timed_triggers_wait
        CHECK ((fires_on IN ('REQUEST_IDLE', 'SLA_NEARLY_BREACHED')) = (wait_minutes IS NOT NULL)),
    ADD CONSTRAINT automation_rules_wait_is_positive CHECK (wait_minutes > 0);

CREATE INDEX automation_runs_rule_request ON automation_runs (rule_id, request_id, created_at);
