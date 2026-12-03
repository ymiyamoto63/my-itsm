SELECT set_config('app.tenant_id', '00000000-0000-0000-0000-000000000001', true);
SELECT set_config('app.service_accounts', 'all', true);
SET LOCAL ROLE "${appDatabaseUser}";

INSERT INTO asset_types (name, attributes)
VALUES
    ('ノート PC', '{シリアル番号,OS,購入日}'),
    ('ソフトウェアのライセンス', '{製品,有効期限}'),
    ('サーバー', '{OS,設置場所}')
ON CONFLICT (tenant_id, lower(name)) DO UPDATE SET attributes = EXCLUDED.attributes;

INSERT INTO assets (type_id, name, owner_id, attributes, service_account_id)
SELECT t.id, a.name, u.id, a.attributes::jsonb, (SELECT id FROM service_accounts WHERE is_default)
FROM (VALUES
    ('ノート PC', 'PC-0001', 'customer@example.com',
     '[{"name": "シリアル番号", "value": "SN-48213"}, {"name": "OS", "value": "Windows 11"}]'),
    ('ノート PC', 'PC-0002', 'customer2@example.com',
     '[{"name": "シリアル番号", "value": "SN-48214"}, {"name": "OS", "value": "macOS"}]'),
    ('ソフトウェアのライセンス', 'Office 2030 (営業部)', NULL,
     '[{"name": "製品", "value": "Office"}, {"name": "有効期限", "value": "2031-03-31"}]'),
    ('サーバー', 'VM-HOST-01', NULL,
     '[{"name": "OS", "value": "Linux"}, {"name": "設置場所", "value": "本社のサーバー室"}]'),
    ('サーバー', 'MAIL-01', NULL, '[{"name": "OS", "value": "Linux"}]'),
    ('サーバー', 'VPN-GW-01', NULL, '[{"name": "OS", "value": "Linux"}]')
) AS a (type_name, name, owner_email, attributes)
JOIN asset_types t ON t.name = a.type_name
LEFT JOIN users u ON u.email = a.owner_email
ON CONFLICT (type_id, service_account_id, lower(name)) DO NOTHING;

INSERT INTO asset_relations (from_id, to_id, kind)
SELECT f.id, t.id, r.kind
FROM (VALUES
    ('MAIL-01', 'VM-HOST-01', 'RUNS_ON'),
    ('VPN-GW-01', 'VM-HOST-01', 'RUNS_ON')
) AS r (from_name, to_name, kind)
JOIN assets f ON f.name = r.from_name
JOIN assets t ON t.name = r.to_name
ON CONFLICT (from_id, to_id) DO NOTHING;

INSERT INTO service_assets (service_id, asset_id)
SELECT s.id, a.id
FROM (VALUES
    ('メール', 'MAIL-01'),
    ('VPN', 'VPN-GW-01')
) AS l (service_name, asset_name)
JOIN services s ON s.name = l.service_name
JOIN assets a ON a.name = l.asset_name
ON CONFLICT DO NOTHING;
