ALTER TABLE staff_fields
    DROP CONSTRAINT staff_fields_kind_is_known,
    ADD CONSTRAINT staff_fields_kind_is_known
        CHECK (kind IN ('SHORT_TEXT', 'LONG_TEXT', 'SELECT', 'MULTI_SELECT', 'DATE', 'NUMBER', 'CHECKBOX', 'USER'));

ALTER TABLE request_type_fields
    DROP CONSTRAINT request_type_fields_kind_is_known,
    ADD CONSTRAINT request_type_fields_kind_is_known
        CHECK (kind IN ('SHORT_TEXT', 'LONG_TEXT', 'SELECT', 'MULTI_SELECT', 'DATE', 'NUMBER', 'CHECKBOX', 'USER'));
