SET LOCAL ROLE "${appDatabaseUser}";

INSERT INTO services (name, description, tier)
SELECT s.name, s.description, s.tier
FROM (VALUES
    ('クラウド基盤', E'仮想サーバー、ストレージ、ネットワークを月額で提供する', 'TIER_1'),
    ('VPN', E'拠点や在宅の端末を、お客様の社内のネットワークにつなぐ', 'TIER_2'),
    ('ログの保管', E'機器とサーバーのログを集め、決めた期間保管する', 'TIER_2'),
    ('ネットワーク監視', E'回線と機器の死活と負荷を 24 時間監視し、異常を知らせる', 'TIER_3'),
    ('ウイルス対策', E'端末のウイルス対策ソフトの配布と定義ファイルの管理', 'TIER_4')
) AS s (name, description, tier)
WHERE NOT EXISTS (SELECT 1 FROM services existing WHERE lower(existing.name) = lower(s.name));

INSERT INTO service_options (service_id, name, description)
SELECT s.id, x.name, x.description
FROM (VALUES
    ('クラウド基盤', '長期バックアップ', E'バックアップを 1 年前まで残し、どの日にも戻せる'),
    ('クラウド基盤', '追加のストレージ', E'ストレージを 1 TB ずつ足せる')
) AS x (service_name, name, description)
JOIN services s ON s.name = x.service_name
ON CONFLICT DO NOTHING;

INSERT INTO service_plans (service_id, name, description, position)
SELECT s.id, x.name, x.description, x.position
FROM (VALUES
    ('クラウド基盤', '標準', E'平日の営業時間に受け付ける', 0),
    ('クラウド基盤', 'プレミアム', E'24 時間受け付け、長期バックアップが付く', 1)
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
JOIN service_options o ON o.service_id = s.id AND o.name = '長期バックアップ'
WHERE s.name = 'クラウド基盤'
ON CONFLICT DO NOTHING;
