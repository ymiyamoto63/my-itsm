ALTER TABLE workflow_statuses
    DROP CONSTRAINT workflow_statuses_category_is_known,
    ADD CONSTRAINT workflow_statuses_category_is_known
        CHECK (category IN ('WAITING_FOR_SUPPORT', 'IN_PROGRESS', 'WAITING_FOR_CUSTOMER', 'WAITING_FOR_VENDOR',
                            'RESOLVED', 'CLOSED'));

ALTER TABLE sla_metrics
    DROP CONSTRAINT sla_metrics_paused_in_is_known,
    ADD CONSTRAINT sla_metrics_paused_in_is_known
        CHECK (paused_in <@ ARRAY['WAITING_FOR_SUPPORT', 'IN_PROGRESS', 'WAITING_FOR_CUSTOMER', 'WAITING_FOR_VENDOR',
                                  'RESOLVED', 'CLOSED']);

ALTER TABLE saved_queue_filters
    DROP CONSTRAINT saved_queue_filters_statuses_is_known,
    ADD CONSTRAINT saved_queue_filters_statuses_is_known
        CHECK (statuses <@ ARRAY['WAITING_FOR_SUPPORT', 'IN_PROGRESS', 'WAITING_FOR_CUSTOMER', 'WAITING_FOR_VENDOR',
                                 'RESOLVED', 'CLOSED']::text[]);
