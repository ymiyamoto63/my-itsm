ALTER TABLE automation_rules
    ADD COLUMN delay_amount integer,
    ADD COLUMN delay_unit   text;

UPDATE automation_rules SET delay_amount = wait_minutes, delay_unit = 'MINUTES' WHERE wait_minutes IS NOT NULL;

ALTER TABLE automation_rules
    DROP CONSTRAINT automation_rules_timed_triggers_wait,
    DROP CONSTRAINT automation_rules_wait_is_positive,
    DROP COLUMN wait_minutes,
    DROP CONSTRAINT automation_rules_fires_on_is_known,
    ADD CONSTRAINT automation_rules_fires_on_is_known
        CHECK (fires_on IN ('REQUEST_CREATED', 'STATUS_CHANGED', 'CUSTOMER_REPLIED', 'COMMENT_ADDED', 'PRIORITY_CHANGED',
                            'ASSIGNEE_CHANGED', 'REQUEST_IDLE', 'STATUS_UNCHANGED', 'SLA_NEARLY_BREACHED')),
    ADD CONSTRAINT automation_rules_delay_unit_is_known
        CHECK (delay_unit IN ('MINUTES', 'WORKING_MINUTES', 'BUSINESS_DAYS')),
    ADD CONSTRAINT automation_rules_timed_triggers_have_a_delay
        CHECK ((fires_on IN ('REQUEST_IDLE', 'STATUS_UNCHANGED', 'SLA_NEARLY_BREACHED')) = (delay_amount IS NOT NULL)
               AND (delay_amount IS NULL) = (delay_unit IS NULL)),
    ADD CONSTRAINT automation_rules_delay_is_positive CHECK (delay_amount > 0),
    ADD CONSTRAINT automation_rules_sla_delays_in_minutes
        CHECK (fires_on <> 'SLA_NEARLY_BREACHED' OR delay_unit = 'MINUTES');
