SET LOCAL ROLE "${appDatabaseUser}";

INSERT INTO services (name, description, tier)
SELECT s.name, s.description, s.tier
FROM (VALUES
    ('メール', E'社内外とのメールの送受信と予定表', 'TIER_1'),
    ('VPN', E'社外から社内のネットワークにつなぐ', 'TIER_2'),
    ('給与システム', E'給与と賞与の計算、明細の配布', 'TIER_2'),
    ('社内ポータル', E'お知らせ、規程、申請書の置き場', 'TIER_3'),
    ('会議室の予約', E'会議室と備品の予約', 'TIER_4')
) AS s (name, description, tier)
WHERE NOT EXISTS (SELECT 1 FROM services existing WHERE lower(existing.name) = lower(s.name));

INSERT INTO service_options (service_id, name, description)
SELECT s.id, x.name, x.description
FROM (VALUES
    ('メール', 'アーカイブ復元', E'削除したメールを 1 年前まで戻す'),
    ('メール', '大容量の添付', E'1 通 100 MB までの添付を送れる')
) AS x (service_name, name, description)
JOIN services s ON s.name = x.service_name
ON CONFLICT DO NOTHING;

INSERT INTO service_plans (service_id, name, description, position)
SELECT s.id, x.name, x.description, x.position
FROM (VALUES
    ('メール', '標準', E'平日の営業時間に受け付ける', 0),
    ('メール', 'プレミアム', E'24 時間受け付け、アーカイブ復元が付く', 1)
) AS x (service_name, name, description, position)
JOIN services s ON s.name = x.service_name
ON CONFLICT DO NOTHING;

INSERT INTO service_plans (service_id, name, description, position)
SELECT s.id, '標準', '', 0
FROM services s
WHERE NOT EXISTS (SELECT 1 FROM service_plans p WHERE p.service_id = s.id);

INSERT INTO service_plan_options (plan_id, option_id)
SELECT p.id, o.id
FROM services s
JOIN service_plans p ON p.service_id = s.id AND p.name = 'プレミアム'
JOIN service_options o ON o.service_id = s.id AND o.name = 'アーカイブ復元'
WHERE s.name = 'メール'
ON CONFLICT DO NOTHING;
