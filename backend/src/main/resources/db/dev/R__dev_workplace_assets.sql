SET LOCAL ROLE "${appDatabaseUser}";

INSERT INTO asset_types (name, attributes)
VALUES
    ('ノート PC', '{シリアル番号,OS,購入日}'),
    ('ソフトウェアのライセンス', '{製品,有効期限}'),
    ('サーバー', '{OS,設置場所}'),
    ('ファイアウォール', '{機種,設置場所}')
ON CONFLICT (lower(name)) DO UPDATE SET attributes = EXCLUDED.attributes;

INSERT INTO assets (type_id, name, owner_id, company_id, organization_id, attributes)
SELECT t.id, a.name, u.id, c.id, o.id, a.attributes::jsonb
FROM (VALUES
    ('ノート PC', 'PC-0001', 'customer@example.com', NULL, 'サンプル商事',
     '[{"name": "シリアル番号", "value": "SN-48213"}, {"name": "OS", "value": "Windows 11"}]'),
    ('ノート PC', 'PC-0002', 'customer2@example.com', NULL, 'サンプル商事',
     '[{"name": "シリアル番号", "value": "SN-48214"}, {"name": "OS", "value": "macOS"}]'),
    ('ソフトウェアのライセンス', 'ウイルス対策ソフト', NULL, 'サンプル商事', NULL,
     '[{"name": "製品", "value": "ウイルス対策"}, {"name": "有効期限", "value": "2031-03-31"}]'),
    ('ファイアウォール', 'FW-01', NULL, NULL, 'サンプル商事',
     '[{"name": "機種", "value": "UTM-200"}, {"name": "設置場所", "value": "東京本社"}]'),
    ('ファイアウォール', 'FW-01', NULL, NULL, 'サンプル商事 大阪支店',
     '[{"name": "機種", "value": "UTM-100"}, {"name": "設置場所", "value": "大阪支店"}]'),
    ('ファイアウォール', 'FW-01', NULL, NULL, 'サンプル工業',
     '[{"name": "機種", "value": "UTM-200"}, {"name": "設置場所", "value": "本社工場"}]'),
    ('サーバー', 'VM-HOST-01', NULL, NULL, NULL,
     '[{"name": "OS", "value": "Linux"}, {"name": "設置場所", "value": "自社のデータセンター"}]'),
    ('サーバー', 'STORAGE-01', NULL, NULL, NULL, '[{"name": "OS", "value": "Linux"}]'),
    ('サーバー', 'VPN-GW-01', NULL, NULL, NULL, '[{"name": "OS", "value": "Linux"}]')
) AS a (type_name, name, owner_email, company_name, organization_name, attributes)
JOIN asset_types t ON t.name = a.type_name
LEFT JOIN users u ON u.email = a.owner_email
LEFT JOIN customer_companies c ON c.name = a.company_name
LEFT JOIN organizations o ON o.name = a.organization_name
ON CONFLICT DO NOTHING;

INSERT INTO asset_relations (from_id, to_id, kind)
SELECT f.id, t.id, r.kind
FROM (VALUES
    ('STORAGE-01', 'VM-HOST-01', 'RUNS_ON'),
    ('VPN-GW-01', 'VM-HOST-01', 'RUNS_ON')
) AS r (from_name, to_name, kind)
JOIN assets f ON f.name = r.from_name
JOIN assets t ON t.name = r.to_name
ON CONFLICT (from_id, to_id) DO NOTHING;

INSERT INTO service_assets (service_id, asset_id)
SELECT s.id, a.id
FROM (VALUES
    ('CLD', 'STORAGE-01'),
    ('NET', 'VPN-GW-01')
) AS l (service_key, asset_name)
JOIN services s ON s.key = l.service_key
JOIN assets a ON a.name = l.asset_name
ON CONFLICT DO NOTHING;
