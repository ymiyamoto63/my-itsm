ALTER TABLE automation_rules DROP CONSTRAINT automation_rules_fires_on_is_known;
ALTER TABLE automation_rules
    ADD CONSTRAINT automation_rules_fires_on_is_known
        CHECK (fires_on IN ('REQUEST_CREATED', 'STATUS_CHANGED', 'CUSTOMER_REPLIED', 'COMMENT_ADDED',
                            'PRIORITY_CHANGED', 'ASSIGNEE_CHANGED', 'REQUEST_IDLE', 'SLA_NEARLY_BREACHED'));
