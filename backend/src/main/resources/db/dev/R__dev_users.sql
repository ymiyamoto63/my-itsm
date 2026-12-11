SET LOCAL ROLE "${appDatabaseUser}";

INSERT INTO users (email, display_name, password_hash, role) VALUES
    ('admin@example.com',    '管理者 太郎',     '{bcrypt}$2a$10$0JdBwLYjaOxRiuFkzF3aIO2GCZkqJiRYeFXEu8TIn4XR6uEnJQCXi', 'AGENT'),
    ('agent@example.com',    'エージェント 花子', '{bcrypt}$2a$10$0JdBwLYjaOxRiuFkzF3aIO2GCZkqJiRYeFXEu8TIn4XR6uEnJQCXi', 'AGENT'),
    ('cloud@example.com',    'クラウド 次郎',   '{bcrypt}$2a$10$0JdBwLYjaOxRiuFkzF3aIO2GCZkqJiRYeFXEu8TIn4XR6uEnJQCXi', 'AGENT'),
    ('security@example.com', 'セキュリティ 桜', '{bcrypt}$2a$10$0JdBwLYjaOxRiuFkzF3aIO2GCZkqJiRYeFXEu8TIn4XR6uEnJQCXi', 'AGENT'),
    ('customer@example.com', '顧客 一郎',       '{bcrypt}$2a$10$0JdBwLYjaOxRiuFkzF3aIO2GCZkqJiRYeFXEu8TIn4XR6uEnJQCXi', 'CUSTOMER'),
    ('customer2@example.com', '顧客 二郎',      '{bcrypt}$2a$10$0JdBwLYjaOxRiuFkzF3aIO2GCZkqJiRYeFXEu8TIn4XR6uEnJQCXi', 'CUSTOMER'),
    ('customer3@example.com', '顧客 三郎',      '{bcrypt}$2a$10$0JdBwLYjaOxRiuFkzF3aIO2GCZkqJiRYeFXEu8TIn4XR6uEnJQCXi', 'CUSTOMER')
ON CONFLICT (email) DO NOTHING;

INSERT INTO api_tokens (user_id, name, token_hash, scope, expires_at)
SELECT id, '開発用', encode(sha256(convert_to('mitsm_dev-admin-api-token', 'UTF8')), 'hex'), 'EVERY_API', now() + interval '365 days'
FROM users WHERE email = 'admin@example.com'
ON CONFLICT (token_hash) DO NOTHING;
