ALTER TABLE saved_queue_filters
    ADD COLUMN reporter_text text NOT NULL DEFAULT '',
    ADD COLUMN created_within_days int CHECK (created_within_days BETWEEN 1 AND 365),
    ADD COLUMN not_updated_for_days int CHECK (not_updated_for_days BETWEEN 1 AND 365),
    ADD COLUMN queue_order text NOT NULL DEFAULT 'RECENTLY_UPDATED',
    ADD CONSTRAINT saved_queue_filters_queue_order_is_known
        CHECK (queue_order IN ('RECENTLY_UPDATED', 'LEAST_RECENTLY_UPDATED', 'NEWEST', 'OLDEST', 'PRIORITY'));
