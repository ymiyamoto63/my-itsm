ALTER TABLE departments ADD COLUMN administers_system boolean NOT NULL DEFAULT false;

CREATE UNIQUE INDEX departments_administers_system_key ON departments (administers_system) WHERE administers_system;

INSERT INTO departments (name, administers_system)
SELECT 'システム管理部', true
WHERE NOT EXISTS (SELECT 1 FROM departments WHERE lower(name) = lower('システム管理部'));

UPDATE departments SET administers_system = true WHERE lower(name) = lower('システム管理部');

INSERT INTO department_members (department_id, user_id, role)
SELECT d.id, u.id, 'LEAD'
FROM departments d CROSS JOIN users u
WHERE d.administers_system AND u.role = 'ADMIN'
ON CONFLICT (department_id, user_id) DO UPDATE SET role = 'LEAD';
