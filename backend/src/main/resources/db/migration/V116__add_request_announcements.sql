CREATE TABLE request_announcements (
    request_id      uuid NOT NULL REFERENCES service_requests (id) ON DELETE CASCADE,
    announcement_id uuid NOT NULL REFERENCES announcements (id) ON DELETE CASCADE,
    PRIMARY KEY (request_id, announcement_id)
);

CREATE INDEX request_announcements_announcement ON request_announcements (announcement_id);
