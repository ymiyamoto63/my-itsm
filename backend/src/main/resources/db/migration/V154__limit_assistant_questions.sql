ALTER TABLE limited_attempts
    DROP CONSTRAINT limited_attempts_kind_is_known,
    ADD CONSTRAINT limited_attempts_kind_is_known CHECK (kind IN ('SIGN_IN_FAILURE', 'PASSWORD_RESET', 'ASSISTANT_QUESTION'));
