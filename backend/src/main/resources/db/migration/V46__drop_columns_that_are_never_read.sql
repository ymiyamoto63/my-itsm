ALTER TABLE alert_escalations DROP COLUMN notified_at;
ALTER TABLE alert_integrations DROP COLUMN created_by;
ALTER TABLE articles DROP COLUMN created_at;
ALTER TABLE on_call_rotations DROP COLUMN updated_at;
ALTER TABLE received_mails DROP COLUMN received_at;
ALTER TABLE reply_templates DROP COLUMN updated_at;
ALTER TABLE request_types DROP COLUMN created_at;
ALTER TABLE saved_queue_filters DROP COLUMN created_at;
