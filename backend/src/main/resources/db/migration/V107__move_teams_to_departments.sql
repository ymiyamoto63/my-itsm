ALTER TABLE teams ADD COLUMN department_id uuid REFERENCES departments (id) ON DELETE CASCADE;

UPDATE teams t
SET department_id = s.department_id
FROM services s
WHERE s.id = t.service_id;

UPDATE teams t
SET name = left(t.name, 40) || ' (' || s.key || ')'
FROM services s
WHERE s.id = t.service_id
  AND EXISTS (
      SELECT 1 FROM teams other
      WHERE other.department_id = t.department_id AND other.name = t.name AND other.id <> t.id
  );

ALTER TABLE teams ALTER COLUMN department_id SET NOT NULL;
ALTER TABLE teams DROP COLUMN service_id;
ALTER TABLE teams ADD CONSTRAINT teams_department_id_name_key UNIQUE (department_id, name);
