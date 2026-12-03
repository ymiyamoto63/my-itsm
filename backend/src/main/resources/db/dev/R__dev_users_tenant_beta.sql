SELECT set_config('app.tenant_id', '00000000-0000-0000-0000-000000000002', true);
SET LOCAL ROLE "${appDatabaseUser}";

INSERT INTO users (email, display_name, password_hash, role) VALUES
    ('admin@example.com',    'ベータ 管理者',     '{bcrypt}$2a$10$0JdBwLYjaOxRiuFkzF3aIO2GCZkqJiRYeFXEu8TIn4XR6uEnJQCXi', 'ADMIN'),
    ('agent@example.com',    'ベータ 担当者',     '{bcrypt}$2a$10$0JdBwLYjaOxRiuFkzF3aIO2GCZkqJiRYeFXEu8TIn4XR6uEnJQCXi', 'AGENT'),
    ('customer@example.com', 'ベータ 顧客',       '{bcrypt}$2a$10$0JdBwLYjaOxRiuFkzF3aIO2GCZkqJiRYeFXEu8TIn4XR6uEnJQCXi', 'CUSTOMER')
ON CONFLICT (tenant_id, email) DO NOTHING;
