USE ROLE ASSISTANT_ADMIN;
USE DATABASE ITSM_ASSISTANT;

DELETE FROM KNOWLEDGE.DOCUMENT_CHUNKS WHERE DOCUMENT_ID LIKE 'CHECK-%';
DELETE FROM KNOWLEDGE.DOCUMENTS WHERE DOCUMENT_ID LIKE 'CHECK-%';
DELETE FROM SECURITY.ENTITLEMENTS WHERE END_USER_ID LIKE 'check-%';

INSERT INTO KNOWLEDGE.DOCUMENTS (DOCUMENT_ID, SOURCE, TITLE, PATH, AUDIENCE_KEYS, PUBLISHED, UPDATED_AT)
SELECT COLUMN1, 'CHECK', COLUMN2, '/portal/CHECK/articles/' || COLUMN1, PARSE_JSON(COLUMN3)::ARRAY, COLUMN4, CURRENT_TIMESTAMP()
FROM VALUES
    ('CHECK-PUBLIC', '一般公開の記事', '["PUBLIC"]', TRUE),
    ('CHECK-SERVICE', '契約者限定の記事', '["SERVICE:check-net"]', TRUE),
    ('CHECK-A', 'A 社だけの記事', '["SERVICE:check-net/COMPANY:check-a"]', TRUE),
    ('CHECK-B', 'B 社だけの記事', '["SERVICE:check-net/COMPANY:check-b"]', TRUE),
    ('CHECK-DRAFT', 'A 社向けの下書き', '["SERVICE:check-net/COMPANY:check-a"]', FALSE),
    ('CHECK-NARROWED', 'A 社から B 社だけに狭めた記事', '["SERVICE:check-net/COMPANY:check-b"]', TRUE);

INSERT INTO KNOWLEDGE.DOCUMENT_CHUNKS (DOCUMENT_ID, CHUNK_NO, CHUNK_TEXT, AUDIENCE_KEYS)
SELECT COLUMN1, 1, COLUMN2 || ' の本文。検査用の合言葉はアジサイ。', PARSE_JSON(COLUMN3)::ARRAY
FROM VALUES
    ('CHECK-PUBLIC', '一般公開の記事', '["PUBLIC"]'),
    ('CHECK-SERVICE', '契約者限定の記事', '["SERVICE:check-net"]'),
    ('CHECK-A', 'A 社だけの記事', '["SERVICE:check-net/COMPANY:check-a"]'),
    ('CHECK-B', 'B 社だけの記事', '["SERVICE:check-net/COMPANY:check-b"]'),
    ('CHECK-DRAFT', 'A 社向けの下書き', '["SERVICE:check-net/COMPANY:check-a"]'),
    ('CHECK-NARROWED', 'A 社から B 社だけに狭めた記事', '["SERVICE:check-net/COMPANY:check-a"]');

INSERT INTO SECURITY.ENTITLEMENTS (END_USER_ID, APP_USER, AUDIENCE_KEY, VALID_FROM, VALID_TO)
SELECT COLUMN1, COLUMN2, COLUMN3, DATEADD(DAY, -30, CURRENT_DATE()), IFF(COLUMN4, DATEADD(DAY, -1, CURRENT_DATE()), NULL)
FROM VALUES
    ('check-alice', 'ITSM_APP', 'PUBLIC', FALSE),
    ('check-alice', 'ITSM_APP', 'SERVICE:check-net/COMPANY:check-a', FALSE),
    ('check-alice', 'ITSM_APP', 'SERVICE:check-net', FALSE),
    ('check-bob', 'ITSM_APP', 'PUBLIC', FALSE),
    ('check-bob', 'ITSM_APP', 'SERVICE:check-net/COMPANY:check-b', FALSE),
    ('check-expired', 'ITSM_APP', 'SERVICE:check-net/COMPANY:check-a', TRUE),
    ('check-elsewhere', 'ITSM_ELSEWHERE', 'SERVICE:check-net/COMPANY:check-a', FALSE);
