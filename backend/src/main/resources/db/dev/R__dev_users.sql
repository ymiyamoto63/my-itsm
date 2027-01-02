SET LOCAL ROLE "${appDatabaseUser}";

INSERT INTO users (email, display_name, password_hash, role) VALUES
    ('admin@example.com',               '管理者 太郎',         '{bcrypt}$2a$10$0JdBwLYjaOxRiuFkzF3aIO2GCZkqJiRYeFXEu8TIn4XR6uEnJQCXi', 'AGENT'),
    ('system.regular@example.com',      'システム管理 社員',   '{bcrypt}$2a$10$0JdBwLYjaOxRiuFkzF3aIO2GCZkqJiRYeFXEu8TIn4XR6uEnJQCXi', 'AGENT'),
    ('network.lead@example.com',        'ネットワーク 責任者', '{bcrypt}$2a$10$0JdBwLYjaOxRiuFkzF3aIO2GCZkqJiRYeFXEu8TIn4XR6uEnJQCXi', 'AGENT'),
    ('network.regular@example.com',     'ネットワーク 社員',   '{bcrypt}$2a$10$0JdBwLYjaOxRiuFkzF3aIO2GCZkqJiRYeFXEu8TIn4XR6uEnJQCXi', 'AGENT'),
    ('network.contract@example.com',    'ネットワーク 派遣',   '{bcrypt}$2a$10$0JdBwLYjaOxRiuFkzF3aIO2GCZkqJiRYeFXEu8TIn4XR6uEnJQCXi', 'AGENT'),
    ('cloud.lead@example.com',          'クラウド 責任者',     '{bcrypt}$2a$10$0JdBwLYjaOxRiuFkzF3aIO2GCZkqJiRYeFXEu8TIn4XR6uEnJQCXi', 'AGENT'),
    ('cloud.regular@example.com',       'クラウド 社員',       '{bcrypt}$2a$10$0JdBwLYjaOxRiuFkzF3aIO2GCZkqJiRYeFXEu8TIn4XR6uEnJQCXi', 'AGENT'),
    ('cloud.contract@example.com',      'クラウド 派遣',       '{bcrypt}$2a$10$0JdBwLYjaOxRiuFkzF3aIO2GCZkqJiRYeFXEu8TIn4XR6uEnJQCXi', 'AGENT'),
    ('security.lead@example.com',       'セキュリティ 責任者', '{bcrypt}$2a$10$0JdBwLYjaOxRiuFkzF3aIO2GCZkqJiRYeFXEu8TIn4XR6uEnJQCXi', 'AGENT'),
    ('security.regular@example.com',    'セキュリティ 社員',   '{bcrypt}$2a$10$0JdBwLYjaOxRiuFkzF3aIO2GCZkqJiRYeFXEu8TIn4XR6uEnJQCXi', 'AGENT'),
    ('security.contract@example.com',   'セキュリティ 派遣',   '{bcrypt}$2a$10$0JdBwLYjaOxRiuFkzF3aIO2GCZkqJiRYeFXEu8TIn4XR6uEnJQCXi', 'AGENT'),
    ('customer@example.com',            '顧客 一郎',           '{bcrypt}$2a$10$0JdBwLYjaOxRiuFkzF3aIO2GCZkqJiRYeFXEu8TIn4XR6uEnJQCXi', 'CUSTOMER'),
    ('customer2@example.com',           '顧客 二郎',           '{bcrypt}$2a$10$0JdBwLYjaOxRiuFkzF3aIO2GCZkqJiRYeFXEu8TIn4XR6uEnJQCXi', 'CUSTOMER'),
    ('customer3@example.com',           '顧客 三郎',           '{bcrypt}$2a$10$0JdBwLYjaOxRiuFkzF3aIO2GCZkqJiRYeFXEu8TIn4XR6uEnJQCXi', 'CUSTOMER')
ON CONFLICT (email) DO NOTHING;

-- why: 作り直さない DB (デモ環境など) に残る、2026-12 の整理の前のスタッフのアカウントを無効にする
UPDATE users SET deactivated_at = now()
WHERE email IN ('agent@example.com', 'cloud@example.com', 'security@example.com') AND deactivated_at IS NULL;

INSERT INTO api_tokens (user_id, name, token_hash, scope, expires_at)
SELECT id, '開発用', encode(sha256(convert_to('mitsm_dev-admin-api-token', 'UTF8')), 'hex'), 'EVERY_API', now() + interval '365 days'
FROM users WHERE email = 'admin@example.com'
ON CONFLICT (token_hash) DO NOTHING;
