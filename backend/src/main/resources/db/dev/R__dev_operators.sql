INSERT INTO operators (email, display_name, password_hash) VALUES
    ('operator@example.com', '運営 次郎', '{bcrypt}$2a$10$0JdBwLYjaOxRiuFkzF3aIO2GCZkqJiRYeFXEu8TIn4XR6uEnJQCXi')
ON CONFLICT (email) DO NOTHING;
