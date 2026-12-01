INSERT INTO organizations (name)
VALUES ('営業部')
ON CONFLICT (lower(name)) DO NOTHING;

INSERT INTO organization_members (organization_id, user_id)
SELECT o.id, u.id
FROM organizations o
JOIN users u ON u.email IN ('customer@example.com', 'customer2@example.com')
WHERE o.name = '営業部'
ON CONFLICT DO NOTHING;
