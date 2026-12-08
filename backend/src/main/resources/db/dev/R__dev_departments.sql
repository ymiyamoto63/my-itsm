SET LOCAL ROLE "${appDatabaseUser}";

INSERT INTO departments (name) VALUES
    ('ネットワーク部'),
    ('クラウド部'),
    ('セキュリティ部')
ON CONFLICT DO NOTHING;

UPDATE departments SET portal_url = 'https://network-portal.example.com/'
WHERE name = 'ネットワーク部' AND portal_url IS NULL;

INSERT INTO department_calendars (department_id, time_zone)
SELECT id, 'Asia/Tokyo' FROM departments
ON CONFLICT (department_id) DO NOTHING;

INSERT INTO department_working_hours (department_id, day_of_week, start_time, end_time)
SELECT c.department_id, d.day_of_week, '09:00', '18:00'
FROM department_calendars c
CROSS JOIN (VALUES ('MONDAY'), ('TUESDAY'), ('WEDNESDAY'), ('THURSDAY'), ('FRIDAY')) AS d (day_of_week)
WHERE NOT EXISTS (SELECT 1 FROM department_working_hours existing WHERE existing.department_id = c.department_id);
