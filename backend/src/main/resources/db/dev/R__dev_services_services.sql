SET LOCAL ROLE "${appDatabaseUser}";

UPDATE services p
SET tier = x.tier
FROM (VALUES
    ('CLD', 'TIER_1'),
    ('NET', 'TIER_2'),
    ('SYS', 'TIER_3'),
    ('SEC', 'TIER_4')
) AS x (key, tier)
WHERE p.key = x.key;

INSERT INTO service_plans (service_id, name, description, position)
SELECT p.id, '標準', '', 0
FROM services p
WHERE NOT EXISTS (SELECT 1 FROM service_plans existing WHERE existing.service_id = p.id);

UPDATE service_plans sp
SET description = E'平日の営業時間に受け付ける'
FROM services p
WHERE p.id = sp.service_id AND p.key = 'CLD' AND sp.name = '標準';

INSERT INTO service_options (service_id, name, description)
SELECT p.id, x.name, x.description
FROM (VALUES
    ('CLD', '長期バックアップ', E'バックアップを 1 年前まで残し、どの日にも戻せる'),
    ('CLD', '追加のストレージ', E'ストレージを 1 TB ずつ足せる')
) AS x (service_key, name, description)
JOIN services p ON p.key = x.service_key
ON CONFLICT DO NOTHING;

INSERT INTO service_plans (service_id, name, description, position)
SELECT p.id, 'プレミアム', E'24 時間受け付け、長期バックアップが付く', 1
FROM services p
WHERE p.key = 'CLD'
ON CONFLICT DO NOTHING;

INSERT INTO service_plan_options (plan_id, option_id)
SELECT sp.id, o.id
FROM services p
JOIN service_plans sp ON sp.service_id = p.id AND sp.name = 'プレミアム'
JOIN service_options o ON o.service_id = p.id AND o.name = '長期バックアップ'
WHERE p.key = 'CLD'
ON CONFLICT DO NOTHING;

UPDATE service_plans sp
SET availability_target = x.target
FROM services p, (VALUES
    ('NET', '標準', 99.9),
    ('CLD', '標準', 99.5),
    ('CLD', 'プレミアム', 99.95)
) AS x (service_key, plan_name, target)
WHERE p.id = sp.service_id AND p.key = x.service_key AND sp.name = x.plan_name
  AND sp.availability_target IS NULL;
