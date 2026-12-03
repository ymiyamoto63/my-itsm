SELECT set_config('app.tenant_id', '00000000-0000-0000-0000-000000000001', true);
SET LOCAL ROLE "${appDatabaseUser}";

INSERT INTO users (email, display_name, password_hash, role) VALUES
    ('admin@example.com',    '管理者 太郎',     '{bcrypt}$2a$10$0JdBwLYjaOxRiuFkzF3aIO2GCZkqJiRYeFXEu8TIn4XR6uEnJQCXi', 'ADMIN'),
    ('agent@example.com',    'エージェント 花子', '{bcrypt}$2a$10$0JdBwLYjaOxRiuFkzF3aIO2GCZkqJiRYeFXEu8TIn4XR6uEnJQCXi', 'AGENT'),
    ('customer@example.com', '顧客 一郎',       '{bcrypt}$2a$10$0JdBwLYjaOxRiuFkzF3aIO2GCZkqJiRYeFXEu8TIn4XR6uEnJQCXi', 'CUSTOMER'),
    ('customer2@example.com', '顧客 二郎',      '{bcrypt}$2a$10$0JdBwLYjaOxRiuFkzF3aIO2GCZkqJiRYeFXEu8TIn4XR6uEnJQCXi', 'CUSTOMER'),
    ('customer3@example.com', '顧客 三郎',      '{bcrypt}$2a$10$0JdBwLYjaOxRiuFkzF3aIO2GCZkqJiRYeFXEu8TIn4XR6uEnJQCXi', 'CUSTOMER')
ON CONFLICT (tenant_id, email) DO NOTHING;
