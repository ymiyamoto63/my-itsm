ALTER TABLE services
    ADD COLUMN portal_icon text NOT NULL DEFAULT 'HEADSET',
    ADD CONSTRAINT services_portal_icon_is_known
        CHECK (portal_icon IN ('HEADSET', 'NETWORK', 'CLOUD', 'SHIELD', 'SERVER', 'MONITOR', 'KEY', 'MAIL', 'DATABASE', 'PHONE'));
