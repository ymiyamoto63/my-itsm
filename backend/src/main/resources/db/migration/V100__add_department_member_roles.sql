ALTER TABLE department_members ADD COLUMN role text NOT NULL DEFAULT 'REGULAR';

UPDATE department_members m
SET role = 'LEAD'
FROM departments d
WHERE d.id = m.department_id AND d.head_id = m.user_id;

ALTER TABLE department_members
    ALTER COLUMN role DROP DEFAULT,
    ADD CONSTRAINT department_members_role_is_known CHECK (role IN ('LEAD', 'REGULAR', 'CONTRACT'));

ALTER TABLE departments DROP COLUMN head_id;
