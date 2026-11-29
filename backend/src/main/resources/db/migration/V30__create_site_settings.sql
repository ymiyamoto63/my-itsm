CREATE TABLE site_settings (
    id               boolean PRIMARY KEY DEFAULT true,
    customer_sign_up boolean NOT NULL DEFAULT false,
    CONSTRAINT site_settings_has_one_row CHECK (id)
);

INSERT INTO site_settings DEFAULT VALUES;
