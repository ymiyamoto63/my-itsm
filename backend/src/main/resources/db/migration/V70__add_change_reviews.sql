ALTER TABLE change_records
    ADD COLUMN result       text,
    ADD COLUMN review_notes text NOT NULL DEFAULT '',
    ADD CONSTRAINT change_records_result_is_known CHECK (result IN ('SUCCESS', 'PARTIAL', 'FAILED')),
    ADD CONSTRAINT change_records_review_notes_need_a_result CHECK (result IS NOT NULL OR review_notes = '');
