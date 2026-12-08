ALTER TABLE departments ADD COLUMN portal_url text;

ALTER TABLE departments ADD CONSTRAINT departments_portal_url_is_web
    CHECK (portal_url IS NULL OR (portal_url ~ '^https?://' AND length(portal_url) <= 2000));
