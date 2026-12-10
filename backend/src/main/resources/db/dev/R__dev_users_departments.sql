SET LOCAL ROLE "${appDatabaseUser}";

INSERT INTO department_members (department_id, user_id, role)
SELECT d.id, u.id, m.role
FROM (VALUES
    ('ネットワーク部', 'agent@example.com', 'LEAD'),
    ('クラウド部', 'agent@example.com', 'REGULAR'),
    ('クラウド部', 'admin@example.com', 'LEAD'),
    ('クラウド部', 'cloud@example.com', 'REGULAR'),
    ('セキュリティ部', 'agent@example.com', 'CONTRACT'),
    ('セキュリティ部', 'security@example.com', 'LEAD'),
    ('システム管理部', 'admin@example.com', 'LEAD'),
    ('システム管理部', 'agent@example.com', 'REGULAR')
) AS m (department, email, role)
JOIN departments d ON d.name = m.department
JOIN users u ON u.email = m.email
ON CONFLICT DO NOTHING;

INSERT INTO department_documents (department_id, title, file_name, content_type, size_bytes, content, text_content, uploader_id)
SELECT d.id, doc.title, doc.file_name, 'text/plain', octet_length(convert_to(doc.body, 'UTF8')), convert_to(doc.body, 'UTF8'), doc.body, u.id
FROM (VALUES
    ('ネットワーク部', 'ルーターの再起動の手順', 'router-restart.txt',
     E'拠点のルーターが応答しないときの手順\n1. 監視画面で拠点の回線の状態を確かめる\n2. 回線が正常なら、リモートでルーターを再起動する\n3. 10 分たっても戻らなければ、保守業者に連絡する (保守の窓口は台帳を参照)')
) AS doc (department, title, file_name, body)
JOIN departments d ON d.name = doc.department
JOIN users u ON u.email = 'agent@example.com'
WHERE NOT EXISTS (
    SELECT 1 FROM department_documents existing
    WHERE existing.department_id = d.id AND existing.file_name = doc.file_name
);
