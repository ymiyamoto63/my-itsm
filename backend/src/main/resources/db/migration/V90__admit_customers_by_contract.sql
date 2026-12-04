DROP TABLE project_portal_customers;
DROP TABLE project_portal_organizations;

ALTER TABLE service_projects DROP CONSTRAINT service_projects_portal_access_is_known;

UPDATE service_projects SET portal_access = 'CONTRACTED' WHERE portal_access = 'INVITED';

ALTER TABLE service_projects
    ADD CONSTRAINT service_projects_portal_access_is_known CHECK (portal_access IN ('EVERYONE', 'CONTRACTED'));
