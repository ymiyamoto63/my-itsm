SET LOCAL ROLE "${appDatabaseUser}";

INSERT INTO departments (name) VALUES
    ('ネットワーク部'),
    ('クラウド部'),
    ('セキュリティ部')
ON CONFLICT DO NOTHING;
