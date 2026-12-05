CREATE TABLE department_calendars (
    department_id uuid PRIMARY KEY REFERENCES departments (id) ON DELETE CASCADE,
    time_zone     text NOT NULL
);

CREATE TABLE department_working_hours (
    department_id uuid NOT NULL REFERENCES department_calendars (department_id) ON DELETE CASCADE,
    day_of_week   text NOT NULL,
    start_time    time NOT NULL,
    end_time      time NOT NULL,
    PRIMARY KEY (department_id, day_of_week),
    CONSTRAINT department_working_hours_day_of_week_is_known CHECK (day_of_week IN
        ('MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY')),
    CONSTRAINT department_working_hours_start_before_end CHECK (start_time < end_time)
);

CREATE TABLE department_holidays (
    department_id uuid NOT NULL REFERENCES department_calendars (department_id) ON DELETE CASCADE,
    date          date NOT NULL,
    name          text NOT NULL,
    PRIMARY KEY (department_id, date)
);

CREATE TEMPORARY TABLE chosen_calendars ON COMMIT DROP AS
SELECT DISTINCT ON (s.department_id) s.department_id, c.service_id, c.time_zone
FROM services s
JOIN service_calendars c ON c.service_id = s.id
ORDER BY s.department_id, s.key;

INSERT INTO department_calendars (department_id, time_zone)
SELECT d.id, coalesce(c.time_zone, 'Asia/Tokyo')
FROM departments d
LEFT JOIN chosen_calendars c ON c.department_id = d.id;

INSERT INTO department_working_hours (department_id, day_of_week, start_time, end_time)
SELECT c.department_id, h.day_of_week, h.start_time, h.end_time
FROM chosen_calendars c
JOIN service_working_hours h ON h.service_id = c.service_id;

INSERT INTO department_working_hours (department_id, day_of_week, start_time, end_time)
SELECT d.id, w.day, TIME '09:00', TIME '18:00'
FROM departments d
CROSS JOIN (VALUES ('MONDAY'), ('TUESDAY'), ('WEDNESDAY'), ('THURSDAY'), ('FRIDAY')) AS w (day)
WHERE NOT EXISTS (SELECT 1 FROM chosen_calendars c WHERE c.department_id = d.id);

INSERT INTO department_holidays (department_id, date, name)
SELECT c.department_id, h.date, h.name
FROM chosen_calendars c
JOIN service_holidays h ON h.service_id = c.service_id;

DROP TABLE service_holidays;
DROP TABLE service_working_hours;
DROP TABLE service_calendars;
