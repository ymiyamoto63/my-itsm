CREATE TABLE project_calendars (
    project_id uuid PRIMARY KEY REFERENCES service_projects (id) ON DELETE CASCADE,
    time_zone  text NOT NULL
);

CREATE TABLE project_working_hours (
    project_id  uuid NOT NULL REFERENCES project_calendars (project_id) ON DELETE CASCADE,
    day_of_week text NOT NULL,
    start_time  time NOT NULL,
    end_time    time NOT NULL,
    PRIMARY KEY (project_id, day_of_week),
    CONSTRAINT project_working_hours_day_of_week_is_known CHECK (day_of_week IN
        ('MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY')),
    CONSTRAINT project_working_hours_start_before_end CHECK (start_time < end_time)
);

CREATE TABLE project_holidays (
    project_id uuid NOT NULL REFERENCES project_calendars (project_id) ON DELETE CASCADE,
    date       date NOT NULL,
    name       text NOT NULL,
    PRIMARY KEY (project_id, date)
);

INSERT INTO project_calendars (project_id, time_zone)
SELECT id, 'Asia/Tokyo' FROM service_projects;

INSERT INTO project_working_hours (project_id, day_of_week, start_time, end_time)
SELECT p.id, d.day_of_week, '09:00', '18:00'
FROM service_projects p
CROSS JOIN (VALUES ('MONDAY'), ('TUESDAY'), ('WEDNESDAY'), ('THURSDAY'), ('FRIDAY')) AS d (day_of_week);
