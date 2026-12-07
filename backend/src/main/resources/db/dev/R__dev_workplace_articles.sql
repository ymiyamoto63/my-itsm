SET LOCAL ROLE "${appDatabaseUser}";

INSERT INTO article_customers (article_id, company_id)
SELECT a.id, c.id
FROM articles a
JOIN customer_companies c ON c.name = 'サンプル商事'
WHERE a.title = 'サンプル商事の拠点から VPN につなぐとき'
ON CONFLICT DO NOTHING;
