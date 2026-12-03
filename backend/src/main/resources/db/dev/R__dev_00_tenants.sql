INSERT INTO tenants (id, slug, name) VALUES
    ('00000000-0000-0000-0000-000000000001', 'sample', 'サンプル商事'),
    ('00000000-0000-0000-0000-000000000002', 'beta', 'ベータ工業')
ON CONFLICT (id) DO UPDATE SET slug = EXCLUDED.slug, name = EXCLUDED.name;
