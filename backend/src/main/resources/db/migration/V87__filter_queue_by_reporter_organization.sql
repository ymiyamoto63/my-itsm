ALTER TABLE saved_queue_filters
    ADD COLUMN organization_ids uuid[] NOT NULL DEFAULT '{}',
    DROP CONSTRAINT saved_queue_filters_queue_order_is_known,
    ADD CONSTRAINT saved_queue_filters_queue_order_is_known
        CHECK (queue_order IN ('RECENTLY_UPDATED', 'LEAST_RECENTLY_UPDATED', 'NEWEST', 'OLDEST', 'PRIORITY', 'ORGANIZATION'));
