SET LOCAL ROLE "${appDatabaseUser}";

INSERT INTO asset_types (name, attributes)
VALUES
    ('ノート PC', '{シリアル番号,OS,購入日}'),
    ('ソフトウェアのライセンス', '{製品,有効期限}'),
    ('サーバー', '{OS,設置場所}')
ON CONFLICT (lower(name)) DO UPDATE SET attributes = EXCLUDED.attributes;

INSERT INTO assets (type_id, name, owner_id, attributes)
SELECT t.id, a.name, u.id, a.attributes::jsonb
FROM (VALUES
    ('ノート PC', 'PC-0001', 'customer@example.com',
     '[{"name": "シリアル番号", "value": "SN-48213"}, {"name": "OS", "value": "Windows 11"}]'),
    ('ノート PC', 'PC-0002', 'customer2@example.com',
     '[{"name": "シリアル番号", "value": "SN-48214"}, {"name": "OS", "value": "macOS"}]'),
    ('ソフトウェアのライセンス', 'ウイルス対策ソフト (サンプル商事)', NULL,
     '[{"name": "製品", "value": "ウイルス対策"}, {"name": "有効期限", "value": "2031-03-31"}]'),
    ('サーバー', 'VM-HOST-01', NULL,
     '[{"name": "OS", "value": "Linux"}, {"name": "設置場所", "value": "本社のサーバー室"}]'),
    ('サーバー', 'STORAGE-01', NULL, '[{"name": "OS", "value": "Linux"}]'),
    ('サーバー', 'VPN-GW-01', NULL, '[{"name": "OS", "value": "Linux"}]')
) AS a (type_name, name, owner_email, attributes)
JOIN asset_types t ON t.name = a.type_name
LEFT JOIN users u ON u.email = a.owner_email
ON CONFLICT (type_id, lower(name)) DO NOTHING;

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
) AS l (support_desk_key, asset_name)
JOIN support_desks s ON s.key = l.support_desk_key
JOIN assets a ON a.name = l.asset_name
ON CONFLICT DO NOTHING;
