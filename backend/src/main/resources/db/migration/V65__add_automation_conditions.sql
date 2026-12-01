UPDATE automation_rules
SET conditions = conditions || '{"workCategories": [], "labels": [], "assignee": "ANY"}'::jsonb;
