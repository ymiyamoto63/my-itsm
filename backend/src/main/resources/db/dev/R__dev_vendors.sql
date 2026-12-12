SET LOCAL ROLE "${appDatabaseUser}";

INSERT INTO vendors (id, name, contact)
VALUES
    (gen_random_uuid(), '回線事業者 (開発用)', '0120-000-000 (24 時間)'),
    (gen_random_uuid(), 'ルーターのメーカー (開発用)', 'support@vendor.example')
ON CONFLICT (name) DO NOTHING;
