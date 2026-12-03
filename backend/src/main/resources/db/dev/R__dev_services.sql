SELECT set_config('app.tenant_id', '00000000-0000-0000-0000-000000000001', true);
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
