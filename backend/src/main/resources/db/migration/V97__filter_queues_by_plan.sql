ALTER TABLE saved_queue_filters ADD COLUMN plan_ids uuid[] NOT NULL DEFAULT '{}';
