INSERT INTO department_members (department_id, user_id, role)
SELECT d.id, u.id, 'LEAD' FROM departments d, users u
WHERE d.administers_system AND u.role = 'ADMIN'
ON CONFLICT (department_id, user_id) DO UPDATE SET role = 'LEAD';

UPDATE users SET role = 'AGENT' WHERE role = 'ADMIN';

ALTER TABLE users DROP CONSTRAINT users_role_is_known;
ALTER TABLE users ADD CONSTRAINT users_role_is_known CHECK (role IN ('CUSTOMER', 'AGENT'));
