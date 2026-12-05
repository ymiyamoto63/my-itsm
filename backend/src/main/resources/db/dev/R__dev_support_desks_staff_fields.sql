SET LOCAL ROLE "${appDatabaseUser}";

INSERT INTO staff_fields (support_desk_id, label, kind, options, position)
SELECT p.id, f.label, f.kind, f.options, f.position
FROM support_desks p
CROSS JOIN (VALUES
    ('影響範囲', 'SELECT', ARRAY['個人', '部署', '全社'], 0),
    ('原因のメモ', 'LONG_TEXT', ARRAY[]::text[], 1),
    ('二次対応', 'USER', ARRAY[]::text[], 2)
) AS f (label, kind, options, position)
WHERE p.key = 'NET'
  AND NOT EXISTS (SELECT 1 FROM staff_fields s WHERE s.support_desk_id = p.id AND s.label = f.label);
