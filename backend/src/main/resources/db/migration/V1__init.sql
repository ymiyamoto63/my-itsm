CREATE TABLE customer_companies (
    id uuid DEFAULT uuidv7() NOT NULL,
    name text NOT NULL,
    CONSTRAINT customer_companies_pkey PRIMARY KEY (id)
);
CREATE UNIQUE INDEX customer_companies_name_key ON customer_companies (lower(name));

CREATE TABLE organizations (
    id uuid DEFAULT uuidv7() NOT NULL,
    name text NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    company_id uuid NOT NULL,
    CONSTRAINT organizations_pkey PRIMARY KEY (id),
    CONSTRAINT organizations_company_id_fkey FOREIGN KEY (company_id) REFERENCES customer_companies(id)
);
CREATE INDEX organizations_company ON organizations (company_id);
CREATE UNIQUE INDEX organizations_name_key ON organizations (lower(name));

CREATE TABLE departments (
    id uuid DEFAULT uuidv7() NOT NULL,
    name text NOT NULL,
    administers_system boolean DEFAULT false NOT NULL,
    portal_url text,
    CONSTRAINT departments_pkey PRIMARY KEY (id),
    CONSTRAINT departments_portal_url_is_web CHECK (((portal_url IS NULL) OR ((portal_url ~ '^https?://'::text) AND (length(portal_url) <= 2000))))
);
CREATE UNIQUE INDEX departments_administers_system_key ON departments (administers_system) WHERE administers_system;
CREATE UNIQUE INDEX departments_name_key ON departments (lower(name));

CREATE TABLE services (
    id uuid DEFAULT uuidv7() NOT NULL,
    key text NOT NULL,
    name text NOT NULL,
    description text DEFAULT ''::text NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    request_counter integer DEFAULT 0 NOT NULL,
    portal_greeting text DEFAULT ''::text NOT NULL,
    portal_color text DEFAULT 'BLUE'::text NOT NULL,
    department_id uuid NOT NULL,
    tier text DEFAULT 'TIER_3'::text NOT NULL,
    portal_icon text DEFAULT 'HEADSET'::text NOT NULL,
    replies_need_approval boolean DEFAULT false NOT NULL,
    CONSTRAINT services_pkey PRIMARY KEY (id),
    CONSTRAINT services_department_id_fkey FOREIGN KEY (department_id) REFERENCES departments(id),
    CONSTRAINT services_key_shape CHECK ((key ~ '^[A-Z][A-Z0-9]{1,9}$'::text)),
    CONSTRAINT services_portal_color_is_known CHECK ((portal_color = ANY (ARRAY['BLUE'::text, 'TEAL'::text, 'GREEN'::text, 'VIOLET'::text, 'ROSE'::text, 'AMBER'::text]))),
    CONSTRAINT services_portal_icon_is_known CHECK ((portal_icon = ANY (ARRAY['HEADSET'::text, 'NETWORK'::text, 'CLOUD'::text, 'SHIELD'::text, 'SERVER'::text, 'MONITOR'::text, 'KEY'::text, 'MAIL'::text, 'DATABASE'::text, 'PHONE'::text]))),
    CONSTRAINT services_tier_is_known CHECK ((tier = ANY (ARRAY['TIER_1'::text, 'TIER_2'::text, 'TIER_3'::text, 'TIER_4'::text])))
);
CREATE INDEX services_department ON services (department_id);
CREATE UNIQUE INDEX services_key_key ON services (key);

CREATE TABLE service_plans (
    id uuid DEFAULT uuidv7() NOT NULL,
    service_id uuid NOT NULL,
    name text NOT NULL,
    description text NOT NULL,
    "position" integer NOT NULL,
    availability_target numeric(6,3),
    CONSTRAINT service_plans_pkey PRIMARY KEY (id),
    CONSTRAINT service_plans_service_id_fkey FOREIGN KEY (service_id) REFERENCES services(id) ON DELETE CASCADE,
    CONSTRAINT service_plans_availability_target_fits CHECK (((availability_target > (0)::numeric) AND (availability_target <= (100)::numeric)))
);
CREATE UNIQUE INDEX service_plans_name_key ON service_plans (service_id, lower(name));

CREATE TABLE contracts (
    id uuid DEFAULT uuidv7() NOT NULL,
    service_id uuid NOT NULL,
    company_id uuid,
    organization_id uuid,
    starts_on date NOT NULL,
    ends_on date,
    plan_id uuid NOT NULL,
    CONSTRAINT contracts_pkey PRIMARY KEY (id),
    CONSTRAINT contracts_company_id_fkey FOREIGN KEY (company_id) REFERENCES customer_companies(id) ON DELETE CASCADE,
    CONSTRAINT contracts_organization_id_fkey FOREIGN KEY (organization_id) REFERENCES organizations(id) ON DELETE CASCADE,
    CONSTRAINT contracts_plan_id_fkey FOREIGN KEY (plan_id) REFERENCES service_plans(id),
    CONSTRAINT contracts_service_id_fkey FOREIGN KEY (service_id) REFERENCES services(id) ON DELETE CASCADE,
    CONSTRAINT contracts_party_is_one CHECK ((num_nonnulls(company_id, organization_id) = 1)),
    CONSTRAINT contracts_period_is_ordered CHECK (((ends_on IS NULL) OR (ends_on >= starts_on)))
);
CREATE INDEX contracts_company ON contracts (company_id);
CREATE INDEX contracts_organization ON contracts (organization_id);
CREATE INDEX contracts_plan ON contracts (plan_id);
CREATE INDEX contracts_service ON contracts (service_id);

CREATE TABLE request_types (
    id uuid DEFAULT uuidv7() NOT NULL,
    service_id uuid NOT NULL,
    name text NOT NULL,
    description text DEFAULT ''::text NOT NULL,
    "position" integer NOT NULL,
    work_category text DEFAULT 'SERVICE_REQUEST'::text NOT NULL,
    group_name text DEFAULT ''::text NOT NULL,
    standard_change boolean DEFAULT false NOT NULL,
    CONSTRAINT request_types_pkey PRIMARY KEY (id),
    CONSTRAINT request_types_service_id_fkey FOREIGN KEY (service_id) REFERENCES services(id) ON DELETE CASCADE,
    CONSTRAINT request_types_standard_change_is_a_change CHECK (((NOT standard_change) OR (work_category = 'CHANGE'::text))),
    CONSTRAINT request_types_work_category_is_known CHECK ((work_category = ANY (ARRAY['SERVICE_REQUEST'::text, 'INCIDENT'::text, 'PROBLEM'::text, 'CHANGE'::text])))
);
CREATE UNIQUE INDEX request_types_id_service_key ON request_types (id, service_id);
CREATE UNIQUE INDEX request_types_service_name_key ON request_types (service_id, name);

CREATE TABLE users (
    id uuid DEFAULT uuidv7() NOT NULL,
    email text NOT NULL,
    display_name text NOT NULL,
    password_hash text,
    role text NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    deactivated_at timestamp with time zone,
    CONSTRAINT users_pkey PRIMARY KEY (id),
    CONSTRAINT users_email_is_lowercase CHECK ((email = lower(email))),
    CONSTRAINT users_role_is_known CHECK ((role = ANY (ARRAY['CUSTOMER'::text, 'AGENT'::text])))
);
CREATE UNIQUE INDEX users_email_key ON users (email);

CREATE TABLE teams (
    id uuid DEFAULT uuidv7() NOT NULL,
    name text NOT NULL,
    assignment text DEFAULT 'MANUAL'::text NOT NULL,
    last_assigned_id uuid,
    department_id uuid NOT NULL,
    digest_address text,
    CONSTRAINT teams_pkey PRIMARY KEY (id),
    CONSTRAINT teams_department_id_name_key UNIQUE (department_id, name),
    CONSTRAINT teams_department_id_fkey FOREIGN KEY (department_id) REFERENCES departments(id) ON DELETE CASCADE,
    CONSTRAINT teams_last_assigned_id_fkey FOREIGN KEY (last_assigned_id) REFERENCES users(id) ON DELETE SET NULL (last_assigned_id),
    CONSTRAINT teams_assignment_is_known CHECK ((assignment = ANY (ARRAY['MANUAL'::text, 'ROUND_ROBIN'::text, 'FEWEST_OPEN'::text]))),
    CONSTRAINT teams_digest_address_fits CHECK (((char_length(digest_address) >= 3) AND (char_length(digest_address) <= 254)))
);
CREATE INDEX teams_last_assigned_id_idx ON teams (last_assigned_id);

CREATE TABLE workflow_statuses (
    id uuid DEFAULT uuidv7() NOT NULL,
    service_id uuid NOT NULL,
    name text NOT NULL,
    category text NOT NULL,
    "position" integer NOT NULL,
    initial boolean DEFAULT false NOT NULL,
    approved_status_id uuid,
    declined_status_id uuid,
    approval_scope text DEFAULT 'EVERY_REQUEST'::text NOT NULL,
    approvals_needed integer DEFAULT 1 NOT NULL,
    CONSTRAINT workflow_statuses_pkey PRIMARY KEY (id),
    CONSTRAINT workflow_statuses_service_id_fkey FOREIGN KEY (service_id) REFERENCES services(id) ON DELETE CASCADE,
    CONSTRAINT workflow_statuses_approval_has_both_outcomes CHECK (((approved_status_id IS NULL) = (declined_status_id IS NULL))),
    CONSTRAINT workflow_statuses_approval_moves_on CHECK (((approved_status_id <> id) AND (declined_status_id <> id))),
    CONSTRAINT workflow_statuses_approval_scope_is_known CHECK ((approval_scope = ANY (ARRAY['EVERY_REQUEST'::text, 'HIGH_RISK_CHANGES'::text]))),
    CONSTRAINT workflow_statuses_approvals_needed_in_range CHECK (((approvals_needed >= 1) AND (approvals_needed <= 10))),
    CONSTRAINT workflow_statuses_category_is_known CHECK ((category = ANY (ARRAY['WAITING_FOR_SUPPORT'::text, 'IN_PROGRESS'::text, 'WAITING_FOR_CUSTOMER'::text, 'WAITING_FOR_VENDOR'::text, 'RESOLVED'::text, 'CLOSED'::text]))),
    CONSTRAINT workflow_statuses_initial_waits_for_support CHECK (((NOT initial) OR (category = 'WAITING_FOR_SUPPORT'::text)))
);
CREATE INDEX workflow_statuses_approved_in_same_service_idx ON workflow_statuses (approved_status_id, service_id);
CREATE INDEX workflow_statuses_declined_in_same_service_idx ON workflow_statuses (declined_status_id, service_id);
CREATE UNIQUE INDEX workflow_statuses_id_service_key ON workflow_statuses (id, service_id);
CREATE UNIQUE INDEX workflow_statuses_initial_key ON workflow_statuses (service_id) WHERE initial;
CREATE UNIQUE INDEX workflow_statuses_name_key ON workflow_statuses (service_id, lower(name));
ALTER TABLE workflow_statuses ADD CONSTRAINT workflow_statuses_approved_in_same_service FOREIGN KEY (approved_status_id, service_id) REFERENCES workflow_statuses(id, service_id);
ALTER TABLE workflow_statuses ADD CONSTRAINT workflow_statuses_declined_in_same_service FOREIGN KEY (declined_status_id, service_id) REFERENCES workflow_statuses(id, service_id);

CREATE TABLE service_requests (
    id uuid DEFAULT uuidv7() NOT NULL,
    service_id uuid NOT NULL,
    number integer NOT NULL,
    request_type_id uuid,
    request_type_name text NOT NULL,
    summary text NOT NULL,
    details text DEFAULT ''::text NOT NULL,
    answers jsonb DEFAULT '[]'::jsonb NOT NULL,
    reporter_id uuid NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    priority text DEFAULT 'MEDIUM'::text NOT NULL,
    assignee_id uuid,
    updated_at timestamp with time zone DEFAULT now() NOT NULL,
    shared_with uuid,
    status_id uuid NOT NULL,
    work_category text DEFAULT 'SERVICE_REQUEST'::text NOT NULL,
    team_id uuid,
    shared_with_company uuid,
    plan_id uuid,
    contract_id uuid,
    original_key text,
    original_reporter text,
    original_customer text,
    original_assignee text,
    CONSTRAINT service_requests_pkey PRIMARY KEY (id),
    CONSTRAINT service_requests_assignee_id_fkey FOREIGN KEY (assignee_id) REFERENCES users(id),
    CONSTRAINT service_requests_contract_id_fkey FOREIGN KEY (contract_id) REFERENCES contracts(id),
    CONSTRAINT service_requests_plan_id_fkey FOREIGN KEY (plan_id) REFERENCES service_plans(id),
    CONSTRAINT service_requests_reporter_id_fkey FOREIGN KEY (reporter_id) REFERENCES users(id),
    CONSTRAINT service_requests_request_type_in_same_service FOREIGN KEY (request_type_id, service_id) REFERENCES request_types(id, service_id) ON DELETE SET NULL (request_type_id),
    CONSTRAINT service_requests_service_id_fkey FOREIGN KEY (service_id) REFERENCES services(id),
    CONSTRAINT service_requests_shared_with_company_fkey FOREIGN KEY (shared_with_company) REFERENCES customer_companies(id) ON DELETE SET NULL,
    CONSTRAINT service_requests_shared_with_fkey FOREIGN KEY (shared_with) REFERENCES organizations(id) ON DELETE SET NULL (shared_with),
    CONSTRAINT service_requests_status_in_same_service FOREIGN KEY (status_id, service_id) REFERENCES workflow_statuses(id, service_id),
    CONSTRAINT service_requests_team_id_fkey FOREIGN KEY (team_id) REFERENCES teams(id) ON DELETE SET NULL (team_id),
    CONSTRAINT service_requests_answers_is_array CHECK ((jsonb_typeof(answers) = 'array'::text)),
    CONSTRAINT service_requests_imported_from_the_migration_account CHECK (((original_key IS NOT NULL) = (reporter_id = '00000000-0000-4000-8000-000000000001'::uuid))),
    CONSTRAINT service_requests_number_is_positive CHECK ((number > 0)),
    CONSTRAINT service_requests_original_fits CHECK (char_length(original_key) BETWEEN 1 AND 100 AND char_length(original_reporter) <= 255 AND char_length(original_customer) <= 255 AND char_length(original_assignee) <= 255),
    CONSTRAINT service_requests_original_only_when_imported CHECK (((original_key IS NOT NULL) OR ((original_reporter IS NULL) AND (original_customer IS NULL) AND (original_assignee IS NULL)))),
    CONSTRAINT service_requests_priority_is_known CHECK ((priority = ANY (ARRAY['HIGHEST'::text, 'HIGH'::text, 'MEDIUM'::text, 'LOW'::text, 'LOWEST'::text]))),
    CONSTRAINT service_requests_shared_with_one CHECK ((num_nonnulls(shared_with, shared_with_company) <= 1)),
    CONSTRAINT service_requests_work_category_is_known CHECK ((work_category = ANY (ARRAY['SERVICE_REQUEST'::text, 'INCIDENT'::text, 'PROBLEM'::text, 'CHANGE'::text])))
);
CREATE INDEX service_requests_assignee ON service_requests (assignee_id, updated_at DESC);
CREATE INDEX service_requests_contract ON service_requests (contract_id);
CREATE INDEX service_requests_plan ON service_requests (plan_id);
CREATE INDEX service_requests_reporter ON service_requests (reporter_id, created_at DESC);
CREATE INDEX service_requests_request_type_in_same_service_idx ON service_requests (request_type_id, service_id);
CREATE INDEX service_requests_shared_with ON service_requests (shared_with, updated_at DESC);
CREATE INDEX service_requests_shared_with_company ON service_requests (shared_with_company);
CREATE INDEX service_requests_status ON service_requests (status_id, service_id, updated_at DESC);
CREATE INDEX service_requests_team_id_idx ON service_requests (team_id);
CREATE UNIQUE INDEX service_requests_original_key ON service_requests (service_id, original_key) WHERE (original_key IS NOT NULL);
CREATE UNIQUE INDEX service_requests_service_number_key ON service_requests (service_id, number);

CREATE TABLE request_activity (
    id uuid DEFAULT uuidv7() NOT NULL,
    request_id uuid NOT NULL,
    actor_id uuid,
    kind text NOT NULL,
    from_value text,
    to_value text,
    body text,
    internal boolean DEFAULT false NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    from_user_id uuid,
    to_user_id uuid,
    from_name text,
    to_name text,
    rule_name text,
    edited_at timestamp with time zone,
    deleted boolean DEFAULT false NOT NULL,
    reply_review text,
    reviewer_id uuid,
    decline_reason text,
    mail_copy text,
    CONSTRAINT request_activity_pkey PRIMARY KEY (id),
    CONSTRAINT request_activity_actor_id_fkey FOREIGN KEY (actor_id) REFERENCES users(id),
    CONSTRAINT request_activity_from_user_id_fkey FOREIGN KEY (from_user_id) REFERENCES users(id),
    CONSTRAINT request_activity_request_id_fkey FOREIGN KEY (request_id) REFERENCES service_requests(id) ON DELETE CASCADE,
    CONSTRAINT request_activity_reviewer_id_fkey FOREIGN KEY (reviewer_id) REFERENCES users(id),
    CONSTRAINT request_activity_to_user_id_fkey FOREIGN KEY (to_user_id) REFERENCES users(id),
    CONSTRAINT request_activity_comment_has_body CHECK (((kind = 'COMMENTED'::text) = (body IS NOT NULL))),
    CONSTRAINT request_activity_decided_reviews_have_a_reviewer CHECK (((reviewer_id IS NOT NULL) = COALESCE((reply_review = ANY (ARRAY['APPROVED'::text, 'DECLINED'::text])), false))),
    CONSTRAINT request_activity_declined_reviews_have_a_reason CHECK (((decline_reason IS NOT NULL) = COALESCE((reply_review = 'DECLINED'::text), false))),
    CONSTRAINT request_activity_deleted_comments_are_empty CHECK (((NOT deleted) OR (body = ''::text))),
    CONSTRAINT request_activity_has_one_actor CHECK ((num_nonnulls(actor_id, rule_name, mail_copy) = 1)),
    CONSTRAINT request_activity_kind_is_known CHECK ((kind = ANY (ARRAY['STATUS_CHANGED'::text, 'ASSIGNEE_CHANGED'::text, 'PRIORITY_CHANGED'::text, 'COMMENTED'::text, 'APPROVAL_DECIDED'::text, 'CHANGE_PLANNED'::text, 'LABELS_CHANGED'::text, 'TEAM_CHANGED'::text, 'MOVED'::text]))),
    CONSTRAINT request_activity_names_fit_the_kind CHECK (
CASE kind
    WHEN 'STATUS_CHANGED'::text THEN ((from_name IS NOT NULL) AND (to_name IS NOT NULL))
    WHEN 'MOVED'::text THEN ((from_name IS NOT NULL) AND (to_name IS NOT NULL))
    WHEN 'TEAM_CHANGED'::text THEN true
    ELSE ((from_name IS NULL) AND (to_name IS NULL))
END),
    CONSTRAINT request_activity_only_comments_are_internal CHECK (((kind = 'COMMENTED'::text) OR (NOT internal))),
    CONSTRAINT request_activity_only_comments_change CHECK (((kind = 'COMMENTED'::text) OR ((edited_at IS NULL) AND (NOT deleted)))),
    CONSTRAINT request_activity_only_replies_are_reviewed CHECK (((reply_review IS NULL) OR ((kind = 'COMMENTED'::text) AND (NOT internal)))),
    CONSTRAINT request_activity_reply_review_is_known CHECK ((reply_review = ANY (ARRAY['PENDING'::text, 'APPROVED'::text, 'DECLINED'::text]))),
    CONSTRAINT request_activity_values_fit_the_kind CHECK (
CASE kind
    WHEN 'ASSIGNEE_CHANGED'::text THEN ((from_value IS NULL) AND (to_value IS NULL) AND (from_user_id IS DISTINCT FROM to_user_id))
    WHEN 'COMMENTED'::text THEN ((from_value IS NULL) AND (to_value IS NULL) AND (from_user_id IS NULL) AND (to_user_id IS NULL))
    WHEN 'APPROVAL_DECIDED'::text THEN ((from_value IS NULL) AND (to_value = ANY (ARRAY['APPROVED'::text, 'DECLINED'::text])) AND (from_user_id IS NULL))
    WHEN 'CHANGE_PLANNED'::text THEN ((from_value IS NULL) AND (to_value = ANY (ARRAY['LOW'::text, 'MEDIUM'::text, 'HIGH'::text])) AND (from_user_id IS NULL) AND (to_user_id IS NULL))
    WHEN 'LABELS_CHANGED'::text THEN ((from_value IS NOT NULL) AND (to_value IS NOT NULL) AND (from_value <> to_value) AND (from_user_id IS NULL) AND (to_user_id IS NULL))
    WHEN 'TEAM_CHANGED'::text THEN ((from_value IS NULL) AND (to_value IS NULL) AND (from_name IS DISTINCT FROM to_name) AND (from_user_id IS NULL) AND (to_user_id IS NULL))
    ELSE ((from_value IS NOT NULL) AND (to_value IS NOT NULL) AND (from_user_id IS NULL) AND (to_user_id IS NULL))
END)
);
CREATE INDEX request_activity_actor_id_idx ON request_activity (actor_id);
CREATE INDEX request_activity_from_user_id_idx ON request_activity (from_user_id);
CREATE INDEX request_activity_pending_replies_idx ON request_activity (request_id) WHERE (reply_review = 'PENDING'::text);
CREATE INDEX request_activity_request ON request_activity (request_id, created_at, id);
CREATE INDEX request_activity_reviewer_id_idx ON request_activity (reviewer_id);
CREATE INDEX request_activity_to_user_id_idx ON request_activity (to_user_id);

CREATE TABLE activity_mentions (
    activity_id uuid NOT NULL,
    user_id uuid NOT NULL,
    CONSTRAINT activity_mentions_pkey PRIMARY KEY (activity_id, user_id),
    CONSTRAINT activity_mentions_activity_id_fkey FOREIGN KEY (activity_id) REFERENCES request_activity(id) ON DELETE CASCADE,
    CONSTRAINT activity_mentions_user_id_fkey FOREIGN KEY (user_id) REFERENCES users(id)
);
CREATE INDEX activity_mentions_user_id_idx ON activity_mentions (user_id);

CREATE TABLE alert_integrations (
    id uuid DEFAULT uuidv7() NOT NULL,
    service_id uuid NOT NULL,
    name text NOT NULL,
    token_hash text NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    last_received_at timestamp with time zone,
    CONSTRAINT alert_integrations_pkey PRIMARY KEY (id),
    CONSTRAINT alert_integrations_token_hash_key UNIQUE (token_hash),
    CONSTRAINT alert_integrations_service_id_fkey FOREIGN KEY (service_id) REFERENCES services(id) ON DELETE CASCADE
);
CREATE INDEX alert_integrations_service_id_idx ON alert_integrations (service_id);

CREATE TABLE alerts (
    id uuid DEFAULT uuidv7() NOT NULL,
    service_id uuid NOT NULL,
    integration_id uuid,
    alias text,
    message text NOT NULL,
    description text DEFAULT ''::text NOT NULL,
    priority text NOT NULL,
    status text DEFAULT 'OPEN'::text NOT NULL,
    occurrences integer DEFAULT 1 NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    last_occurred_at timestamp with time zone DEFAULT now() NOT NULL,
    responder_id uuid,
    acknowledged_by uuid,
    acknowledged_at timestamp with time zone,
    closed_by uuid,
    closed_at timestamp with time zone,
    request_id uuid,
    CONSTRAINT alerts_pkey PRIMARY KEY (id),
    CONSTRAINT alerts_acknowledged_by_fkey FOREIGN KEY (acknowledged_by) REFERENCES users(id),
    CONSTRAINT alerts_closed_by_fkey FOREIGN KEY (closed_by) REFERENCES users(id),
    CONSTRAINT alerts_integration_id_fkey FOREIGN KEY (integration_id) REFERENCES alert_integrations(id) ON DELETE SET NULL (integration_id),
    CONSTRAINT alerts_request_id_fkey FOREIGN KEY (request_id) REFERENCES service_requests(id) ON DELETE SET NULL (request_id),
    CONSTRAINT alerts_responder_id_fkey FOREIGN KEY (responder_id) REFERENCES users(id),
    CONSTRAINT alerts_service_id_fkey FOREIGN KEY (service_id) REFERENCES services(id) ON DELETE CASCADE,
    CONSTRAINT alerts_check CHECK (((status = 'CLOSED'::text) = (closed_at IS NOT NULL))),
    CONSTRAINT alerts_check1 CHECK (((acknowledged_at IS NULL) = (acknowledged_by IS NULL))),
    CONSTRAINT alerts_occurrences_check CHECK ((occurrences >= 1)),
    CONSTRAINT alerts_priority_is_known CHECK ((priority = ANY (ARRAY['HIGHEST'::text, 'HIGH'::text, 'MEDIUM'::text, 'LOW'::text, 'LOWEST'::text]))),
    CONSTRAINT alerts_status_is_known CHECK ((status = ANY (ARRAY['OPEN'::text, 'ACKNOWLEDGED'::text, 'CLOSED'::text])))
);
CREATE INDEX alerts_acknowledged_by_idx ON alerts (acknowledged_by);
CREATE INDEX alerts_closed_by_idx ON alerts (closed_by);
CREATE INDEX alerts_request_id_idx ON alerts (request_id);
CREATE INDEX alerts_responder_id_idx ON alerts (responder_id);
CREATE INDEX alerts_service_id_status_idx ON alerts (service_id, status);
CREATE UNIQUE INDEX alerts_open_alias_idx ON alerts (integration_id, alias) WHERE (status <> 'CLOSED'::text);

CREATE TABLE alert_escalations (
    alert_id uuid NOT NULL,
    "position" integer NOT NULL,
    CONSTRAINT alert_escalations_pkey PRIMARY KEY (alert_id, "position"),
    CONSTRAINT alert_escalations_alert_id_fkey FOREIGN KEY (alert_id) REFERENCES alerts(id) ON DELETE CASCADE,
    CONSTRAINT alert_escalations_position_check CHECK (("position" >= 0))
);

CREATE TABLE announcements (
    id uuid DEFAULT uuidv7() NOT NULL,
    service_id uuid,
    title text NOT NULL,
    body text NOT NULL,
    tone text NOT NULL,
    starts_at timestamp with time zone NOT NULL,
    ends_at timestamp with time zone,
    notified_at timestamp with time zone,
    CONSTRAINT announcements_pkey PRIMARY KEY (id),
    CONSTRAINT announcements_service_id_fkey FOREIGN KEY (service_id) REFERENCES services(id) ON DELETE CASCADE,
    CONSTRAINT announcements_ends_after_start CHECK (((ends_at IS NULL) OR (ends_at > starts_at))),
    CONSTRAINT announcements_tone_is_known CHECK ((tone = ANY (ARRAY['INFO'::text, 'MAINTENANCE'::text, 'OUTAGE'::text])))
);
CREATE INDEX announcements_service_id_idx ON announcements (service_id);

CREATE TABLE announcement_customers (
    announcement_id uuid NOT NULL,
    company_id uuid,
    organization_id uuid,
    CONSTRAINT announcement_customers_announcement_id_fkey FOREIGN KEY (announcement_id) REFERENCES announcements(id) ON DELETE CASCADE,
    CONSTRAINT announcement_customers_company_id_fkey FOREIGN KEY (company_id) REFERENCES customer_companies(id) ON DELETE CASCADE,
    CONSTRAINT announcement_customers_organization_id_fkey FOREIGN KEY (organization_id) REFERENCES organizations(id) ON DELETE CASCADE,
    CONSTRAINT announcement_customers_customer_is_one CHECK ((num_nonnulls(company_id, organization_id) = 1))
);
CREATE INDEX announcement_customers_company ON announcement_customers (company_id);
CREATE INDEX announcement_customers_organization ON announcement_customers (organization_id);
CREATE UNIQUE INDEX announcement_customers_key ON announcement_customers (announcement_id, COALESCE(company_id, organization_id));

CREATE TABLE api_tokens (
    id uuid DEFAULT uuidv7() NOT NULL,
    user_id uuid NOT NULL,
    name text NOT NULL,
    token_hash text NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    last_used_at timestamp with time zone,
    scope text NOT NULL,
    expires_at timestamp with time zone NOT NULL,
    CONSTRAINT api_tokens_pkey PRIMARY KEY (id),
    CONSTRAINT api_tokens_token_hash_key UNIQUE (token_hash),
    CONSTRAINT api_tokens_user_id_fkey FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT api_tokens_scope_is_known CHECK ((scope = ANY (ARRAY['EVERY_API'::text, 'MCP_TOOLS'::text])))
);
CREATE INDEX api_tokens_user_id_idx ON api_tokens (user_id);

CREATE TABLE approval_delegations (
    user_id uuid NOT NULL,
    delegate_id uuid NOT NULL,
    CONSTRAINT approval_delegations_pkey PRIMARY KEY (user_id),
    CONSTRAINT approval_delegations_delegate_id_fkey FOREIGN KEY (delegate_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT approval_delegations_user_id_fkey FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT approval_delegations_not_to_oneself CHECK ((delegate_id <> user_id))
);
CREATE INDEX approval_delegations_delegate ON approval_delegations (delegate_id);

CREATE TABLE articles (
    id uuid DEFAULT uuidv7() NOT NULL,
    service_id uuid NOT NULL,
    title text NOT NULL,
    body text NOT NULL,
    published boolean DEFAULT false NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL,
    audience text DEFAULT 'CONTRACTED'::text NOT NULL,
    CONSTRAINT articles_pkey PRIMARY KEY (id),
    CONSTRAINT articles_service_id_fkey FOREIGN KEY (service_id) REFERENCES services(id) ON DELETE CASCADE,
    CONSTRAINT articles_audience_is_known CHECK ((audience = ANY (ARRAY['PUBLIC'::text, 'CONTRACTED'::text, 'CUSTOMERS'::text, 'STAFF'::text])))
);
CREATE INDEX articles_service ON articles (service_id, updated_at DESC);

CREATE TABLE article_customers (
    article_id uuid NOT NULL,
    company_id uuid,
    organization_id uuid,
    CONSTRAINT article_customers_article_id_fkey FOREIGN KEY (article_id) REFERENCES articles(id) ON DELETE CASCADE,
    CONSTRAINT article_customers_company_id_fkey FOREIGN KEY (company_id) REFERENCES customer_companies(id) ON DELETE CASCADE,
    CONSTRAINT article_customers_organization_id_fkey FOREIGN KEY (organization_id) REFERENCES organizations(id) ON DELETE CASCADE,
    CONSTRAINT article_customers_customer_is_one CHECK ((num_nonnulls(company_id, organization_id) = 1))
);
CREATE INDEX article_customers_company ON article_customers (company_id);
CREATE INDEX article_customers_organization ON article_customers (organization_id);
CREATE UNIQUE INDEX article_customers_key ON article_customers (article_id, COALESCE(company_id, organization_id));

CREATE TABLE article_feedback (
    article_id uuid NOT NULL,
    user_id uuid NOT NULL,
    helpful boolean NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT article_feedback_pkey PRIMARY KEY (article_id, user_id),
    CONSTRAINT article_feedback_article_id_fkey FOREIGN KEY (article_id) REFERENCES articles(id) ON DELETE CASCADE,
    CONSTRAINT article_feedback_user_id_fkey FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);
CREATE INDEX article_feedback_user_id_idx ON article_feedback (user_id);

CREATE TABLE article_thumbnails (
    article_id uuid NOT NULL,
    image bytea NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT article_thumbnails_pkey PRIMARY KEY (article_id),
    CONSTRAINT article_thumbnails_article_id_fkey FOREIGN KEY (article_id) REFERENCES articles(id) ON DELETE CASCADE
);

CREATE TABLE asset_types (
    id uuid DEFAULT uuidv7() NOT NULL,
    name text NOT NULL,
    attributes text[] DEFAULT '{}'::text[] NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT asset_types_pkey PRIMARY KEY (id),
    CONSTRAINT asset_types_attributes_are_few CHECK ((cardinality(attributes) <= 20))
);
CREATE UNIQUE INDEX asset_types_name_key ON asset_types (lower(name));

CREATE TABLE assets (
    id uuid DEFAULT uuidv7() NOT NULL,
    type_id uuid NOT NULL,
    name text NOT NULL,
    owner_id uuid,
    attributes jsonb DEFAULT '[]'::jsonb NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL,
    company_id uuid,
    organization_id uuid,
    CONSTRAINT assets_pkey PRIMARY KEY (id),
    CONSTRAINT assets_company_id_fkey FOREIGN KEY (company_id) REFERENCES customer_companies(id),
    CONSTRAINT assets_organization_id_fkey FOREIGN KEY (organization_id) REFERENCES organizations(id),
    CONSTRAINT assets_owner_id_fkey FOREIGN KEY (owner_id) REFERENCES users(id) ON DELETE SET NULL (owner_id),
    CONSTRAINT assets_type_id_fkey FOREIGN KEY (type_id) REFERENCES asset_types(id),
    CONSTRAINT assets_attributes_is_array CHECK ((jsonb_typeof(attributes) = 'array'::text)),
    CONSTRAINT assets_customer_is_one CHECK ((num_nonnulls(company_id, organization_id) <= 1))
);
CREATE INDEX assets_company ON assets (company_id);
CREATE INDEX assets_organization ON assets (organization_id);
CREATE INDEX assets_owner_id_idx ON assets (owner_id);
CREATE UNIQUE INDEX assets_type_customer_name_key ON assets (type_id, COALESCE(company_id, organization_id), lower(name)) NULLS NOT DISTINCT;

CREATE TABLE asset_relations (
    id uuid DEFAULT uuidv7() NOT NULL,
    from_id uuid NOT NULL,
    to_id uuid NOT NULL,
    kind text NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT asset_relations_pkey PRIMARY KEY (id),
    CONSTRAINT asset_relations_once UNIQUE (from_id, to_id),
    CONSTRAINT asset_relations_from_id_fkey FOREIGN KEY (from_id) REFERENCES assets(id) ON DELETE CASCADE,
    CONSTRAINT asset_relations_to_id_fkey FOREIGN KEY (to_id) REFERENCES assets(id) ON DELETE CASCADE,
    CONSTRAINT asset_relations_join_two_assets CHECK ((from_id <> to_id)),
    CONSTRAINT asset_relations_kind_is_known CHECK ((kind = ANY (ARRAY['DEPENDS_ON'::text, 'RUNS_ON'::text, 'PART_OF'::text])))
);
CREATE INDEX asset_relations_to_id_idx ON asset_relations (to_id);

CREATE TABLE assistant_settings (
    id boolean DEFAULT true NOT NULL,
    enabled boolean DEFAULT true NOT NULL,
    CONSTRAINT assistant_settings_pkey PRIMARY KEY (id),
    CONSTRAINT assistant_settings_has_one_row CHECK (id)
);

CREATE TABLE attachments (
    id uuid NOT NULL,
    uploader_id uuid NOT NULL,
    activity_id uuid,
    file_name text NOT NULL,
    content_type text NOT NULL,
    size_bytes integer NOT NULL,
    content bytea NOT NULL,
    uploaded_at timestamp with time zone DEFAULT clock_timestamp() NOT NULL,
    request_id uuid,
    CONSTRAINT attachments_pkey PRIMARY KEY (id),
    CONSTRAINT attachments_activity_id_fkey FOREIGN KEY (activity_id) REFERENCES request_activity(id) ON DELETE CASCADE,
    CONSTRAINT attachments_request_id_fkey FOREIGN KEY (request_id) REFERENCES service_requests(id) ON DELETE CASCADE,
    CONSTRAINT attachments_uploader_id_fkey FOREIGN KEY (uploader_id) REFERENCES users(id),
    CONSTRAINT attachments_on_a_request_or_a_comment CHECK (((request_id IS NULL) OR (activity_id IS NULL))),
    CONSTRAINT attachments_size_matches_content CHECK (((size_bytes > 0) AND (size_bytes = octet_length(content))))
);
CREATE INDEX attachments_activity_id_idx ON attachments (activity_id);
CREATE INDEX attachments_request_id_idx ON attachments (request_id);
CREATE INDEX attachments_uploaded_at_idx ON attachments (uploaded_at);
CREATE INDEX attachments_uploader_id_idx ON attachments (uploader_id);

CREATE TABLE audit_entries (
    id uuid DEFAULT uuidv7() NOT NULL,
    occurred_at timestamp with time zone DEFAULT now() NOT NULL,
    actor_id uuid NOT NULL,
    action text NOT NULL,
    subject text NOT NULL,
    changes jsonb NOT NULL,
    CONSTRAINT audit_entries_pkey PRIMARY KEY (id),
    CONSTRAINT audit_entries_actor_id_fkey FOREIGN KEY (actor_id) REFERENCES users(id),
    CONSTRAINT audit_entries_action_is_known CHECK ((action = ANY (ARRAY['USER_INVITED'::text, 'ACCOUNT_CHANGED'::text, 'ASSISTANT_CHANGED'::text, 'SERVICE_DESK_RENAMED'::text, 'BRAND_COLOR_CHANGED'::text, 'LOGO_CHANGED'::text, 'LOGO_REMOVED'::text, 'CUSTOMER_COMPANY_CREATED'::text, 'CUSTOMER_COMPANY_RENAMED'::text, 'CUSTOMER_COMPANY_DELETED'::text, 'DEPARTMENT_CREATED'::text, 'DEPARTMENT_CHANGED'::text, 'DEPARTMENT_DELETED'::text, 'DEPARTMENT_DOCUMENT_ADDED'::text, 'DEPARTMENT_DOCUMENT_DELETED'::text, 'ORGANIZATION_CREATED'::text, 'ORGANIZATION_RENAMED'::text, 'ORGANIZATION_DELETED'::text, 'ORGANIZATION_MOVED'::text, 'ORGANIZATION_MEMBER_ADDED'::text, 'ORGANIZATION_MEMBER_REMOVED'::text, 'SERVICE_CREATED'::text, 'SERVICE_DETAILS_CHANGED'::text, 'PORTAL_CHANGED'::text, 'CALENDAR_CHANGED'::text, 'REQUEST_TYPE_CREATED'::text, 'REQUEST_TYPE_CHANGED'::text, 'REQUEST_TYPE_DELETED'::text, 'EMAIL_CHANNEL_CHANGED'::text, 'EMAIL_CHANNEL_DELETED'::text, 'WEBHOOK_CREATED'::text, 'WEBHOOK_DELETED'::text, 'ON_CALL_CHANGED'::text, 'ON_CALL_DELETED'::text, 'ALERT_INTEGRATION_CREATED'::text, 'ALERT_INTEGRATION_DELETED'::text, 'ESCALATION_CHANGED'::text, 'TEAM_CREATED'::text, 'TEAM_CHANGED'::text, 'TEAM_DELETED'::text, 'STAFF_FIELDS_CHANGED'::text, 'SLA_METRICS_CHANGED'::text, 'WORKFLOW_CHANGED'::text, 'SLA_GOALS_CHANGED'::text, 'CUSTOMER_NOTICE_CHANGED'::text, 'CUSTOMER_NOTICE_RESET'::text, 'AUTOMATION_RULE_CREATED'::text, 'AUTOMATION_RULE_CHANGED'::text, 'AUTOMATION_RULE_DELETED'::text, 'ASSET_TYPE_CREATED'::text, 'ASSET_TYPE_CHANGED'::text, 'ASSET_TYPE_DELETED'::text, 'ANNOUNCEMENT_CREATED'::text, 'ANNOUNCEMENT_CHANGED'::text, 'ANNOUNCEMENT_DELETED'::text, 'ANNOUNCEMENT_NOTIFIED'::text, 'SERVICE_CHANGED'::text, 'CONTRACT_CREATED'::text, 'CONTRACT_CHANGED'::text, 'CONTRACT_DELETED'::text, 'PAST_REQUESTS_IMPORTED'::text, 'MONTHLY_REPORT_CHANGED'::text, 'CHANGE_FREEZE_ADDED'::text, 'CHANGE_FREEZE_REMOVED'::text, 'MAINTENANCE_WINDOWS_CHANGED'::text, 'RETENTION_CHANGED'::text, 'LEGAL_HOLD_PLACED'::text, 'LEGAL_HOLD_LIFTED'::text, 'DATA_PURGED'::text, 'VENDOR_ADDED'::text, 'VENDOR_CHANGED'::text, 'VENDOR_REMOVED'::text, 'RECURRING_WORK_ADDED'::text, 'RECURRING_WORK_CHANGED'::text, 'RECURRING_WORK_REMOVED'::text])))
);
CREATE INDEX audit_entries_actor_id_idx ON audit_entries (actor_id);

CREATE TABLE automation_rules (
    id uuid DEFAULT uuidv7() NOT NULL,
    service_id uuid NOT NULL,
    name text NOT NULL,
    enabled boolean NOT NULL,
    fires_on text NOT NULL,
    conditions jsonb NOT NULL,
    actions jsonb NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    delay_amount integer,
    delay_unit text,
    CONSTRAINT automation_rules_pkey PRIMARY KEY (id),
    CONSTRAINT automation_rules_service_id_fkey FOREIGN KEY (service_id) REFERENCES services(id) ON DELETE CASCADE,
    CONSTRAINT automation_rules_delay_is_positive CHECK ((delay_amount > 0)),
    CONSTRAINT automation_rules_delay_unit_is_known CHECK ((delay_unit = ANY (ARRAY['MINUTES'::text, 'WORKING_MINUTES'::text, 'BUSINESS_DAYS'::text]))),
    CONSTRAINT automation_rules_fires_on_is_known CHECK ((fires_on = ANY (ARRAY['REQUEST_CREATED'::text, 'STATUS_CHANGED'::text, 'CUSTOMER_REPLIED'::text, 'COMMENT_ADDED'::text, 'PRIORITY_CHANGED'::text, 'ASSIGNEE_CHANGED'::text, 'REQUEST_IDLE'::text, 'STATUS_UNCHANGED'::text, 'SLA_NEARLY_BREACHED'::text]))),
    CONSTRAINT automation_rules_sla_delays_in_minutes CHECK (((fires_on <> 'SLA_NEARLY_BREACHED'::text) OR (delay_unit = 'MINUTES'::text))),
    CONSTRAINT automation_rules_timed_triggers_have_a_delay CHECK ((((fires_on = ANY (ARRAY['REQUEST_IDLE'::text, 'STATUS_UNCHANGED'::text, 'SLA_NEARLY_BREACHED'::text])) = (delay_amount IS NOT NULL)) AND ((delay_amount IS NULL) = (delay_unit IS NULL))))
);
CREATE INDEX automation_rules_service ON automation_rules (service_id, created_at);

CREATE TABLE automation_runs (
    id uuid DEFAULT uuidv7() NOT NULL,
    rule_id uuid NOT NULL,
    request_id uuid NOT NULL,
    outcome text NOT NULL,
    detail text NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT automation_runs_pkey PRIMARY KEY (id),
    CONSTRAINT automation_runs_request_id_fkey FOREIGN KEY (request_id) REFERENCES service_requests(id) ON DELETE CASCADE,
    CONSTRAINT automation_runs_rule_id_fkey FOREIGN KEY (rule_id) REFERENCES automation_rules(id) ON DELETE CASCADE,
    CONSTRAINT automation_runs_outcome_is_known CHECK ((outcome = ANY (ARRAY['SUCCEEDED'::text, 'FAILED'::text])))
);
CREATE INDEX automation_runs_request_id_idx ON automation_runs (request_id);
CREATE INDEX automation_runs_rule ON automation_runs (rule_id, created_at DESC);
CREATE INDEX automation_runs_rule_request ON automation_runs (rule_id, request_id, created_at);

CREATE TABLE branding (
    id boolean DEFAULT true NOT NULL,
    name text NOT NULL,
    color text DEFAULT 'INDIGO'::text NOT NULL,
    CONSTRAINT branding_pkey PRIMARY KEY (id),
    CONSTRAINT branding_color_is_known CHECK ((color = ANY (ARRAY['INDIGO'::text, 'BLUE'::text, 'TEAL'::text, 'GREEN'::text, 'VIOLET'::text, 'ROSE'::text, 'SLATE'::text]))),
    CONSTRAINT branding_has_one_row CHECK (id),
    CONSTRAINT branding_name_is_not_blank CHECK ((btrim(name) <> ''::text))
);

CREATE TABLE change_freezes (
    id uuid NOT NULL,
    name text NOT NULL,
    starts_at timestamp with time zone NOT NULL,
    ends_at timestamp with time zone NOT NULL,
    CONSTRAINT change_freezes_pkey PRIMARY KEY (id),
    CONSTRAINT change_freezes_ends_after_start CHECK ((ends_at > starts_at)),
    CONSTRAINT change_freezes_name_fits CHECK (((char_length(name) >= 1) AND (char_length(name) <= 100)))
);

CREATE TABLE change_records (
    request_id uuid NOT NULL,
    emergency boolean NOT NULL,
    rollback_plan text NOT NULL,
    result text,
    review_notes text DEFAULT ''::text NOT NULL,
    risk text,
    planned_start timestamp with time zone,
    planned_end timestamp with time zone,
    CONSTRAINT change_records_pkey PRIMARY KEY (request_id),
    CONSTRAINT change_records_request_id_fkey FOREIGN KEY (request_id) REFERENCES service_requests(id) ON DELETE CASCADE,
    CONSTRAINT change_records_ends_after_it_starts CHECK ((planned_end > planned_start)),
    CONSTRAINT change_records_plan_is_whole CHECK ((((risk IS NULL) = (planned_start IS NULL)) AND ((planned_start IS NULL) = (planned_end IS NULL)))),
    CONSTRAINT change_records_result_is_known CHECK ((result = ANY (ARRAY['SUCCESS'::text, 'PARTIAL'::text, 'FAILED'::text]))),
    CONSTRAINT change_records_review_notes_need_a_result CHECK (((result IS NOT NULL) OR (review_notes = ''::text))),
    CONSTRAINT change_records_risk_is_known CHECK ((risk = ANY (ARRAY['LOW'::text, 'MEDIUM'::text, 'HIGH'::text])))
);
CREATE INDEX change_records_planned_start ON change_records (planned_start) WHERE (planned_start IS NOT NULL);

CREATE TABLE service_options (
    id uuid DEFAULT uuidv7() NOT NULL,
    service_id uuid NOT NULL,
    name text NOT NULL,
    description text NOT NULL,
    CONSTRAINT service_options_pkey PRIMARY KEY (id),
    CONSTRAINT service_options_service_id_fkey FOREIGN KEY (service_id) REFERENCES services(id) ON DELETE CASCADE
);
CREATE UNIQUE INDEX service_options_name_key ON service_options (service_id, lower(name));

CREATE TABLE contract_options (
    contract_id uuid NOT NULL,
    option_id uuid NOT NULL,
    CONSTRAINT contract_options_pkey PRIMARY KEY (contract_id, option_id),
    CONSTRAINT contract_options_contract_id_fkey FOREIGN KEY (contract_id) REFERENCES contracts(id) ON DELETE CASCADE,
    CONSTRAINT contract_options_option_id_fkey FOREIGN KEY (option_id) REFERENCES service_options(id)
);
CREATE INDEX contract_options_option ON contract_options (option_id);

CREATE TABLE customer_notice_templates (
    service_id uuid NOT NULL,
    event text NOT NULL,
    enabled boolean NOT NULL,
    subject text NOT NULL,
    body text NOT NULL,
    CONSTRAINT customer_notice_templates_pkey PRIMARY KEY (service_id, event),
    CONSTRAINT customer_notice_templates_service_id_fkey FOREIGN KEY (service_id) REFERENCES services(id) ON DELETE CASCADE,
    CONSTRAINT customer_notice_templates_event_is_known CHECK ((event = ANY (ARRAY['SUBMITTED'::text, 'REPLIED'::text, 'STATUS_CHANGED'::text])))
);

CREATE TABLE department_calendars (
    department_id uuid NOT NULL,
    time_zone text NOT NULL,
    CONSTRAINT department_calendars_pkey PRIMARY KEY (department_id),
    CONSTRAINT department_calendars_department_id_fkey FOREIGN KEY (department_id) REFERENCES departments(id) ON DELETE CASCADE
);

CREATE TABLE department_documents (
    id uuid DEFAULT uuidv7() NOT NULL,
    department_id uuid NOT NULL,
    title text NOT NULL,
    file_name text NOT NULL,
    content_type text NOT NULL,
    size_bytes integer NOT NULL,
    content bytea NOT NULL,
    text_content text NOT NULL,
    uploader_id uuid,
    uploaded_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT department_documents_pkey PRIMARY KEY (id),
    CONSTRAINT department_documents_department_id_fkey FOREIGN KEY (department_id) REFERENCES departments(id) ON DELETE CASCADE,
    CONSTRAINT department_documents_uploader_id_fkey FOREIGN KEY (uploader_id) REFERENCES users(id) ON DELETE SET NULL,
    CONSTRAINT department_documents_size_matches_content CHECK (((size_bytes > 0) AND (size_bytes = octet_length(content))))
);
CREATE INDEX department_documents_department_id_idx ON department_documents (department_id);
CREATE INDEX department_documents_uploader_id_idx ON department_documents (uploader_id);

CREATE TABLE department_holidays (
    department_id uuid NOT NULL,
    date date NOT NULL,
    name text NOT NULL,
    CONSTRAINT department_holidays_pkey PRIMARY KEY (department_id, date),
    CONSTRAINT department_holidays_department_id_fkey FOREIGN KEY (department_id) REFERENCES department_calendars(department_id) ON DELETE CASCADE
);

CREATE TABLE department_members (
    department_id uuid NOT NULL,
    user_id uuid NOT NULL,
    role text NOT NULL,
    CONSTRAINT department_members_pkey PRIMARY KEY (department_id, user_id),
    CONSTRAINT department_members_department_id_fkey FOREIGN KEY (department_id) REFERENCES departments(id) ON DELETE CASCADE,
    CONSTRAINT department_members_user_id_fkey FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT department_members_role_is_known CHECK ((role = ANY (ARRAY['LEAD'::text, 'REGULAR'::text, 'CONTRACT'::text])))
);
CREATE INDEX department_members_user ON department_members (user_id);

CREATE TABLE department_working_hours (
    department_id uuid NOT NULL,
    day_of_week text NOT NULL,
    start_time time without time zone NOT NULL,
    end_time time without time zone NOT NULL,
    CONSTRAINT department_working_hours_pkey PRIMARY KEY (department_id, day_of_week),
    CONSTRAINT department_working_hours_department_id_fkey FOREIGN KEY (department_id) REFERENCES department_calendars(department_id) ON DELETE CASCADE,
    CONSTRAINT department_working_hours_day_of_week_is_known CHECK ((day_of_week = ANY (ARRAY['MONDAY'::text, 'TUESDAY'::text, 'WEDNESDAY'::text, 'THURSDAY'::text, 'FRIDAY'::text, 'SATURDAY'::text, 'SUNDAY'::text]))),
    CONSTRAINT department_working_hours_start_before_end CHECK ((start_time < end_time))
);

CREATE TABLE escalation_steps (
    department_id uuid NOT NULL,
    "position" integer NOT NULL,
    after_minutes integer NOT NULL,
    target text NOT NULL,
    user_id uuid,
    CONSTRAINT escalation_steps_pkey PRIMARY KEY (department_id, "position"),
    CONSTRAINT escalation_steps_department_id_fkey FOREIGN KEY (department_id) REFERENCES departments(id) ON DELETE CASCADE,
    CONSTRAINT escalation_steps_user_id_fkey FOREIGN KEY (user_id) REFERENCES users(id),
    CONSTRAINT escalation_steps_after_minutes_check CHECK (((after_minutes >= 1) AND (after_minutes <= 1440))),
    CONSTRAINT escalation_steps_check CHECK (((target = 'USER'::text) = (user_id IS NOT NULL))),
    CONSTRAINT escalation_steps_position_check CHECK (("position" >= 0)),
    CONSTRAINT escalation_steps_target_is_known CHECK ((target = ANY (ARRAY['NEXT_ON_CALL'::text, 'ADMINS'::text, 'USER'::text])))
);
CREATE INDEX escalation_steps_user_id_idx ON escalation_steps (user_id);

CREATE TABLE legal_holds (
    id uuid DEFAULT uuidv7() NOT NULL,
    company_id uuid,
    request_id uuid,
    placed_by uuid NOT NULL,
    placed_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT legal_holds_pkey PRIMARY KEY (id),
    CONSTRAINT legal_holds_company_id_key UNIQUE (company_id),
    CONSTRAINT legal_holds_request_id_key UNIQUE (request_id),
    CONSTRAINT legal_holds_company_id_fkey FOREIGN KEY (company_id) REFERENCES customer_companies(id) ON DELETE CASCADE,
    CONSTRAINT legal_holds_placed_by_fkey FOREIGN KEY (placed_by) REFERENCES users(id),
    CONSTRAINT legal_holds_request_id_fkey FOREIGN KEY (request_id) REFERENCES service_requests(id) ON DELETE CASCADE,
    CONSTRAINT legal_holds_target_is_one CHECK ((num_nonnulls(company_id, request_id) = 1))
);
CREATE INDEX legal_holds_placed_by_idx ON legal_holds (placed_by);

CREATE TABLE limited_attempts (
    id uuid DEFAULT uuidv7() NOT NULL,
    kind text NOT NULL,
    account text NOT NULL,
    client_address text NOT NULL,
    attempted_at timestamp with time zone NOT NULL,
    CONSTRAINT limited_attempts_pkey PRIMARY KEY (id),
    CONSTRAINT limited_attempts_kind_is_known CHECK ((kind = ANY (ARRAY['SIGN_IN_FAILURE'::text, 'PASSWORD_RESET'::text, 'ASSISTANT_QUESTION'::text])))
);
CREATE INDEX limited_attempts_account ON limited_attempts (kind, account, attempted_at);
CREATE INDEX limited_attempts_attempted_at ON limited_attempts (attempted_at);
CREATE INDEX limited_attempts_client_address ON limited_attempts (kind, client_address, attempted_at);

CREATE TABLE logos (
    id boolean DEFAULT true NOT NULL,
    image bytea NOT NULL,
    updated_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT logos_pkey PRIMARY KEY (id),
    CONSTRAINT logos_has_one_row CHECK (id)
);

CREATE TABLE maintenance_windows (
    company_id uuid NOT NULL,
    day_of_week text NOT NULL,
    starts_at time without time zone NOT NULL,
    ends_at time without time zone NOT NULL,
    CONSTRAINT maintenance_windows_pkey PRIMARY KEY (company_id, day_of_week, starts_at),
    CONSTRAINT maintenance_windows_company_id_fkey FOREIGN KEY (company_id) REFERENCES customer_companies(id) ON DELETE CASCADE,
    CONSTRAINT maintenance_windows_day_of_week_is_known CHECK ((day_of_week = ANY (ARRAY['MONDAY'::text, 'TUESDAY'::text, 'WEDNESDAY'::text, 'THURSDAY'::text, 'FRIDAY'::text, 'SATURDAY'::text, 'SUNDAY'::text]))),
    CONSTRAINT maintenance_windows_has_a_length CHECK ((ends_at <> starts_at))
);

CREATE TABLE major_incidents (
    request_id uuid NOT NULL,
    declared_by uuid NOT NULL,
    declared_at timestamp with time zone NOT NULL,
    cause text,
    actions text,
    reviewed_by uuid,
    reviewed_at timestamp with time zone,
    CONSTRAINT major_incidents_pkey PRIMARY KEY (request_id),
    CONSTRAINT major_incidents_declared_by_fkey FOREIGN KEY (declared_by) REFERENCES users(id),
    CONSTRAINT major_incidents_request_id_fkey FOREIGN KEY (request_id) REFERENCES service_requests(id) ON DELETE CASCADE,
    CONSTRAINT major_incidents_reviewed_by_fkey FOREIGN KEY (reviewed_by) REFERENCES users(id),
    CONSTRAINT major_incidents_review_is_whole CHECK ((((cause IS NULL) AND (actions IS NULL) AND (reviewed_at IS NULL) AND (reviewed_by IS NULL)) OR ((cause IS NOT NULL) AND (actions IS NOT NULL) AND (reviewed_at IS NOT NULL) AND (reviewed_by IS NOT NULL))))
);
CREATE INDEX major_incidents_declared_by_idx ON major_incidents (declared_by);
CREATE INDEX major_incidents_reviewed_by_idx ON major_incidents (reviewed_by);

CREATE TABLE monthly_reports (
    company_id uuid NOT NULL,
    send_day smallint NOT NULL,
    sent_through date NOT NULL,
    CONSTRAINT monthly_reports_pkey PRIMARY KEY (company_id),
    CONSTRAINT monthly_reports_company_id_fkey FOREIGN KEY (company_id) REFERENCES customer_companies(id) ON DELETE CASCADE,
    CONSTRAINT monthly_reports_send_day_fits CHECK (((send_day >= 1) AND (send_day <= 28))),
    CONSTRAINT monthly_reports_sent_through_is_a_month CHECK ((EXTRACT(day FROM sent_through) = (1)::numeric))
);

CREATE TABLE monthly_report_recipients (
    company_id uuid NOT NULL,
    user_id uuid NOT NULL,
    CONSTRAINT monthly_report_recipients_pkey PRIMARY KEY (company_id, user_id),
    CONSTRAINT monthly_report_recipients_company_id_fkey FOREIGN KEY (company_id) REFERENCES monthly_reports(company_id) ON DELETE CASCADE,
    CONSTRAINT monthly_report_recipients_user_id_fkey FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);
CREATE INDEX monthly_report_recipients_user ON monthly_report_recipients (user_id);

CREATE TABLE oauth_clients (
    id text NOT NULL,
    name text NOT NULL,
    redirect_uris text[] NOT NULL,
    secret_hash text,
    CONSTRAINT oauth_clients_pkey PRIMARY KEY (id)
);

CREATE TABLE oauth_codes (
    code_hash text NOT NULL,
    client_id text NOT NULL,
    user_id uuid NOT NULL,
    redirect_uri text NOT NULL,
    code_challenge text NOT NULL,
    expires_at timestamp with time zone NOT NULL,
    CONSTRAINT oauth_codes_pkey PRIMARY KEY (code_hash),
    CONSTRAINT oauth_codes_client_id_fkey FOREIGN KEY (client_id) REFERENCES oauth_clients(id) ON DELETE CASCADE,
    CONSTRAINT oauth_codes_user_id_fkey FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);
CREATE INDEX oauth_codes_client_id_idx ON oauth_codes (client_id);
CREATE INDEX oauth_codes_user_id_idx ON oauth_codes (user_id);

CREATE TABLE on_call_rotations (
    department_id uuid NOT NULL,
    first_handoff timestamp without time zone NOT NULL,
    shift_days integer NOT NULL,
    CONSTRAINT on_call_rotations_pkey PRIMARY KEY (department_id),
    CONSTRAINT on_call_rotations_department_id_fkey FOREIGN KEY (department_id) REFERENCES departments(id) ON DELETE CASCADE,
    CONSTRAINT on_call_rotations_shift_days_check CHECK (((shift_days >= 1) AND (shift_days <= 28)))
);

CREATE TABLE on_call_members (
    department_id uuid NOT NULL,
    "position" integer NOT NULL,
    user_id uuid NOT NULL,
    CONSTRAINT on_call_members_pkey PRIMARY KEY (department_id, "position"),
    CONSTRAINT on_call_members_department_id_user_id_key UNIQUE (department_id, user_id),
    CONSTRAINT on_call_members_department_id_fkey FOREIGN KEY (department_id) REFERENCES on_call_rotations(department_id) ON DELETE CASCADE,
    CONSTRAINT on_call_members_user_id_fkey FOREIGN KEY (user_id) REFERENCES users(id),
    CONSTRAINT on_call_members_position_check CHECK (("position" >= 0))
);
CREATE INDEX on_call_members_user_id_idx ON on_call_members (user_id);

CREATE TABLE on_call_overrides (
    id uuid DEFAULT uuidv7() NOT NULL,
    department_id uuid NOT NULL,
    user_id uuid NOT NULL,
    starts_at timestamp with time zone NOT NULL,
    ends_at timestamp with time zone NOT NULL,
    CONSTRAINT on_call_overrides_pkey PRIMARY KEY (id),
    CONSTRAINT on_call_overrides_department_id_fkey FOREIGN KEY (department_id) REFERENCES on_call_rotations(department_id) ON DELETE CASCADE,
    CONSTRAINT on_call_overrides_user_id_fkey FOREIGN KEY (user_id) REFERENCES users(id),
    CONSTRAINT on_call_overrides_check CHECK ((ends_at > starts_at))
);
CREATE INDEX on_call_overrides_department_id_idx ON on_call_overrides (department_id);
CREATE INDEX on_call_overrides_user_id_idx ON on_call_overrides (user_id);

CREATE TABLE organization_members (
    organization_id uuid NOT NULL,
    user_id uuid NOT NULL,
    CONSTRAINT organization_members_pkey PRIMARY KEY (organization_id, user_id),
    CONSTRAINT organization_members_organization_id_fkey FOREIGN KEY (organization_id) REFERENCES organizations(id) ON DELETE CASCADE,
    CONSTRAINT organization_members_user_id_fkey FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);
CREATE INDEX organization_members_user_id_idx ON organization_members (user_id);

CREATE TABLE outgoing_mails (
    id uuid DEFAULT uuidv7() NOT NULL,
    recipient text NOT NULL,
    reply_to text,
    subject text NOT NULL,
    body text NOT NULL,
    attempts integer NOT NULL,
    next_attempt_at timestamp with time zone NOT NULL,
    given_up_at timestamp with time zone,
    CONSTRAINT outgoing_mails_pkey PRIMARY KEY (id)
);
CREATE INDEX outgoing_mails_due_idx ON outgoing_mails (next_attempt_at) WHERE (given_up_at IS NULL);

CREATE TABLE password_setup_tokens (
    token_hash text NOT NULL,
    user_id uuid NOT NULL,
    expires_at timestamp with time zone NOT NULL,
    CONSTRAINT password_setup_tokens_pkey PRIMARY KEY (token_hash),
    CONSTRAINT password_setup_tokens_user_id_fkey FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);
CREATE INDEX password_setup_tokens_user_id_idx ON password_setup_tokens (user_id);

CREATE TABLE plan_sla_calendars (
    plan_id uuid NOT NULL,
    around_the_clock boolean NOT NULL,
    CONSTRAINT plan_sla_calendars_pkey PRIMARY KEY (plan_id),
    CONSTRAINT plan_sla_calendars_plan_id_fkey FOREIGN KEY (plan_id) REFERENCES service_plans(id) ON DELETE CASCADE
);

CREATE TABLE sla_metrics (
    id uuid DEFAULT uuidv7() NOT NULL,
    service_id uuid NOT NULL,
    name text NOT NULL,
    starts_on text NOT NULL,
    stops_on text NOT NULL,
    paused_in text[] DEFAULT '{}'::text[] NOT NULL,
    "position" integer NOT NULL,
    CONSTRAINT sla_metrics_pkey PRIMARY KEY (id),
    CONSTRAINT sla_metrics_service_id_name_key UNIQUE (service_id, name),
    CONSTRAINT sla_metrics_service_id_fkey FOREIGN KEY (service_id) REFERENCES services(id) ON DELETE CASCADE,
    CONSTRAINT sla_metrics_paused_in_is_known CHECK ((paused_in <@ ARRAY['WAITING_FOR_SUPPORT'::text, 'IN_PROGRESS'::text, 'WAITING_FOR_CUSTOMER'::text, 'WAITING_FOR_VENDOR'::text, 'RESOLVED'::text, 'CLOSED'::text])),
    CONSTRAINT sla_metrics_starts_on_is_known CHECK ((starts_on = ANY (ARRAY['REQUEST_CREATED'::text, 'WORK_STARTED'::text]))),
    CONSTRAINT sla_metrics_stops_on_is_known CHECK ((stops_on = ANY (ARRAY['FIRST_REPLY'::text, 'WORK_STARTED'::text, 'RESOLVED'::text])))
);

CREATE TABLE plan_sla_goals (
    plan_id uuid NOT NULL,
    priority text NOT NULL,
    target_minutes integer NOT NULL,
    metric_id uuid NOT NULL,
    CONSTRAINT plan_sla_goals_pkey PRIMARY KEY (plan_id, metric_id, priority),
    CONSTRAINT plan_sla_goals_metric_id_fkey FOREIGN KEY (metric_id) REFERENCES sla_metrics(id) ON DELETE CASCADE,
    CONSTRAINT plan_sla_goals_plan_id_fkey FOREIGN KEY (plan_id) REFERENCES service_plans(id) ON DELETE CASCADE,
    CONSTRAINT plan_sla_goals_priority_is_known CHECK ((priority = ANY (ARRAY['HIGHEST'::text, 'HIGH'::text, 'MEDIUM'::text, 'LOW'::text, 'LOWEST'::text]))),
    CONSTRAINT plan_sla_goals_target_fits CHECK (((target_minutes >= 1) AND (target_minutes <= 60000)))
);
CREATE INDEX plan_sla_goals_metric_id_idx ON plan_sla_goals (metric_id);

CREATE TABLE problem_records (
    request_id uuid NOT NULL,
    root_cause text NOT NULL,
    workaround text NOT NULL,
    known_error boolean NOT NULL,
    CONSTRAINT problem_records_pkey PRIMARY KEY (request_id),
    CONSTRAINT problem_records_request_id_fkey FOREIGN KEY (request_id) REFERENCES service_requests(id) ON DELETE CASCADE,
    CONSTRAINT problem_records_known_error_has_workaround CHECK (((NOT known_error) OR (workaround <> ''::text)))
);
CREATE INDEX problem_records_known_error_idx ON problem_records (request_id) WHERE known_error;

CREATE TABLE received_mails (
    message_id text NOT NULL,
    CONSTRAINT received_mails_pkey PRIMARY KEY (message_id)
);

CREATE TABLE recurring_works (
    id uuid NOT NULL,
    service_id uuid NOT NULL,
    request_type_id uuid NOT NULL,
    summary text NOT NULL,
    details text DEFAULT ''::text NOT NULL,
    reporter_id uuid NOT NULL,
    priority text NOT NULL,
    frequency text NOT NULL,
    weekday text,
    month_day smallint,
    interval_months smallint DEFAULT 1 NOT NULL,
    time_of_day time without time zone NOT NULL,
    starts_on date NOT NULL,
    ends_on date,
    holiday_policy text NOT NULL,
    enabled boolean DEFAULT true NOT NULL,
    next_run_at timestamp with time zone,
    CONSTRAINT recurring_works_pkey PRIMARY KEY (id),
    CONSTRAINT recurring_works_reporter_id_fkey FOREIGN KEY (reporter_id) REFERENCES users(id),
    CONSTRAINT recurring_works_request_type_id_fkey FOREIGN KEY (request_type_id) REFERENCES request_types(id) ON DELETE CASCADE,
    CONSTRAINT recurring_works_service_id_fkey FOREIGN KEY (service_id) REFERENCES services(id) ON DELETE CASCADE,
    CONSTRAINT recurring_works_details_fit CHECK ((char_length(details) <= 10000)),
    CONSTRAINT recurring_works_ends_after_start CHECK ((ends_on >= starts_on)),
    CONSTRAINT recurring_works_frequency_is_known CHECK ((frequency = ANY (ARRAY['DAILY'::text, 'WEEKLY'::text, 'MONTHLY'::text]))),
    CONSTRAINT recurring_works_holiday_policy_is_known CHECK ((holiday_policy = ANY (ARRAY['KEEP'::text, 'SKIP'::text, 'BEFORE'::text, 'AFTER'::text]))),
    CONSTRAINT recurring_works_interval_fits CHECK (((interval_months >= 1) AND (interval_months <= 12))),
    CONSTRAINT recurring_works_month_day_fits CHECK (((month_day >= 1) AND (month_day <= 31))),
    CONSTRAINT recurring_works_month_day_only_monthly CHECK (((frequency = 'MONTHLY'::text) = (month_day IS NOT NULL))),
    CONSTRAINT recurring_works_priority_is_known CHECK ((priority = ANY (ARRAY['HIGHEST'::text, 'HIGH'::text, 'MEDIUM'::text, 'LOW'::text, 'LOWEST'::text]))),
    CONSTRAINT recurring_works_summary_fits CHECK (((char_length(summary) >= 1) AND (char_length(summary) <= 255))),
    CONSTRAINT recurring_works_weekday_is_known CHECK ((weekday = ANY (ARRAY['MONDAY'::text, 'TUESDAY'::text, 'WEDNESDAY'::text, 'THURSDAY'::text, 'FRIDAY'::text, 'SATURDAY'::text, 'SUNDAY'::text]))),
    CONSTRAINT recurring_works_weekday_only_weekly CHECK (((frequency = 'WEEKLY'::text) = (weekday IS NOT NULL)))
);
CREATE INDEX recurring_works_next_run_at_idx ON recurring_works (next_run_at) WHERE enabled;
CREATE INDEX recurring_works_reporter_id_idx ON recurring_works (reporter_id);
CREATE INDEX recurring_works_request_type_id_idx ON recurring_works (request_type_id);
CREATE INDEX recurring_works_service_id_idx ON recurring_works (service_id);

CREATE TABLE reply_templates (
    id uuid DEFAULT uuidv7() NOT NULL,
    service_id uuid NOT NULL,
    name text NOT NULL,
    body text NOT NULL,
    CONSTRAINT reply_templates_pkey PRIMARY KEY (id),
    CONSTRAINT reply_templates_service_id_name_key UNIQUE (service_id, name),
    CONSTRAINT reply_templates_service_id_fkey FOREIGN KEY (service_id) REFERENCES services(id) ON DELETE CASCADE
);

CREATE TABLE request_announcements (
    request_id uuid NOT NULL,
    announcement_id uuid NOT NULL,
    CONSTRAINT request_announcements_pkey PRIMARY KEY (request_id, announcement_id),
    CONSTRAINT request_announcements_announcement_id_fkey FOREIGN KEY (announcement_id) REFERENCES announcements(id) ON DELETE CASCADE,
    CONSTRAINT request_announcements_request_id_fkey FOREIGN KEY (request_id) REFERENCES service_requests(id) ON DELETE CASCADE
);
CREATE INDEX request_announcements_announcement ON request_announcements (announcement_id);

CREATE TABLE request_approvals (
    id uuid DEFAULT uuidv7() NOT NULL,
    request_id uuid NOT NULL,
    status_id uuid NOT NULL,
    approved_status_id uuid NOT NULL,
    declined_status_id uuid NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    approvals_needed integer DEFAULT 1 NOT NULL,
    CONSTRAINT request_approvals_pkey PRIMARY KEY (id),
    CONSTRAINT request_approvals_approved_status_id_fkey FOREIGN KEY (approved_status_id) REFERENCES workflow_statuses(id) ON DELETE CASCADE,
    CONSTRAINT request_approvals_declined_status_id_fkey FOREIGN KEY (declined_status_id) REFERENCES workflow_statuses(id) ON DELETE CASCADE,
    CONSTRAINT request_approvals_request_id_fkey FOREIGN KEY (request_id) REFERENCES service_requests(id) ON DELETE CASCADE,
    CONSTRAINT request_approvals_status_id_fkey FOREIGN KEY (status_id) REFERENCES workflow_statuses(id) ON DELETE CASCADE,
    CONSTRAINT request_approvals_approvals_needed_in_range CHECK (((approvals_needed >= 1) AND (approvals_needed <= 10)))
);
CREATE INDEX request_approvals_approved_status_id_idx ON request_approvals (approved_status_id);
CREATE INDEX request_approvals_declined_status_id_idx ON request_approvals (declined_status_id);
CREATE INDEX request_approvals_status_id_idx ON request_approvals (status_id);
CREATE UNIQUE INDEX request_approvals_one_per_request ON request_approvals (request_id);

CREATE TABLE request_approval_approvers (
    approval_id uuid NOT NULL,
    user_id uuid NOT NULL,
    approved_at timestamp with time zone,
    decided_by uuid,
    CONSTRAINT request_approval_approvers_pkey PRIMARY KEY (approval_id, user_id),
    CONSTRAINT request_approval_approvers_approval_id_fkey FOREIGN KEY (approval_id) REFERENCES request_approvals(id) ON DELETE CASCADE,
    CONSTRAINT request_approval_approvers_decided_by_fkey FOREIGN KEY (decided_by) REFERENCES users(id),
    CONSTRAINT request_approval_approvers_user_id_fkey FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT request_approval_approvers_decided_with_its_time CHECK (((approved_at IS NULL) = (decided_by IS NULL)))
);
CREATE INDEX request_approval_approvers_decided_by ON request_approval_approvers (decided_by);
CREATE INDEX request_approval_approvers_user_id_idx ON request_approval_approvers (user_id);

CREATE TABLE request_articles (
    article_id uuid NOT NULL,
    request_id uuid NOT NULL,
    CONSTRAINT request_articles_pkey PRIMARY KEY (article_id),
    CONSTRAINT request_articles_article_id_fkey FOREIGN KEY (article_id) REFERENCES articles(id) ON DELETE CASCADE,
    CONSTRAINT request_articles_request_id_fkey FOREIGN KEY (request_id) REFERENCES service_requests(id) ON DELETE CASCADE
);
CREATE INDEX request_articles_request_id_idx ON request_articles (request_id);

CREATE TABLE request_assets (
    request_id uuid NOT NULL,
    asset_id uuid NOT NULL,
    CONSTRAINT request_assets_pkey PRIMARY KEY (request_id, asset_id),
    CONSTRAINT request_assets_asset_id_fkey FOREIGN KEY (asset_id) REFERENCES assets(id) ON DELETE CASCADE,
    CONSTRAINT request_assets_request_id_fkey FOREIGN KEY (request_id) REFERENCES service_requests(id) ON DELETE CASCADE
);
CREATE INDEX request_assets_asset_id_idx ON request_assets (asset_id);

CREATE TABLE request_key_aliases (
    service_id uuid NOT NULL,
    number integer NOT NULL,
    request_id uuid NOT NULL,
    CONSTRAINT request_key_aliases_pkey PRIMARY KEY (service_id, number),
    CONSTRAINT request_key_aliases_request_id_fkey FOREIGN KEY (request_id) REFERENCES service_requests(id) ON DELETE CASCADE,
    CONSTRAINT request_key_aliases_service_id_fkey FOREIGN KEY (service_id) REFERENCES services(id),
    CONSTRAINT request_key_aliases_number_is_positive CHECK ((number > 0))
);
CREATE INDEX request_key_aliases_request_id_idx ON request_key_aliases (request_id);

CREATE TABLE request_labels (
    request_id uuid NOT NULL,
    label text NOT NULL,
    CONSTRAINT request_labels_pkey PRIMARY KEY (request_id, label),
    CONSTRAINT request_labels_request_id_fkey FOREIGN KEY (request_id) REFERENCES service_requests(id) ON DELETE CASCADE,
    CONSTRAINT request_labels_label_check CHECK (((label <> ''::text) AND (length(label) <= 50) AND (label !~ '\s'::text)))
);
CREATE INDEX request_labels_label_idx ON request_labels (label);

CREATE TABLE request_links (
    id uuid DEFAULT uuidv7() NOT NULL,
    from_id uuid NOT NULL,
    to_id uuid NOT NULL,
    kind text NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT request_links_pkey PRIMARY KEY (id),
    CONSTRAINT request_links_once UNIQUE (from_id, to_id),
    CONSTRAINT request_links_from_id_fkey FOREIGN KEY (from_id) REFERENCES service_requests(id) ON DELETE CASCADE,
    CONSTRAINT request_links_to_id_fkey FOREIGN KEY (to_id) REFERENCES service_requests(id) ON DELETE CASCADE,
    CONSTRAINT request_links_kind_is_known CHECK ((kind = ANY (ARRAY['RELATES'::text, 'DUPLICATES'::text, 'BLOCKS'::text, 'CAUSED_BY'::text, 'FIXED_BY'::text]))),
    CONSTRAINT request_links_not_to_itself CHECK ((from_id <> to_id))
);
CREATE INDEX request_links_to_id_idx ON request_links (to_id);
CREATE UNIQUE INDEX request_links_one_cause ON request_links (from_id) WHERE (kind = 'CAUSED_BY'::text);
CREATE UNIQUE INDEX request_links_one_fix ON request_links (from_id) WHERE (kind = 'FIXED_BY'::text);

CREATE TABLE request_mail_copies (
    request_id uuid NOT NULL,
    email text NOT NULL,
    added_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT request_mail_copies_pkey PRIMARY KEY (request_id, email),
    CONSTRAINT request_mail_copies_request_id_fkey FOREIGN KEY (request_id) REFERENCES service_requests(id) ON DELETE CASCADE,
    CONSTRAINT request_mail_copies_email_is_lowercase CHECK ((email = lower(email)))
);

CREATE TABLE request_participants (
    request_id uuid NOT NULL,
    user_id uuid NOT NULL,
    added_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT request_participants_pkey PRIMARY KEY (request_id, user_id),
    CONSTRAINT request_participants_request_id_fkey FOREIGN KEY (request_id) REFERENCES service_requests(id) ON DELETE CASCADE,
    CONSTRAINT request_participants_user_id_fkey FOREIGN KEY (user_id) REFERENCES users(id)
);
CREATE INDEX request_participants_user_id_idx ON request_participants (user_id);

CREATE TABLE request_services (
    request_id uuid NOT NULL,
    service_id uuid NOT NULL,
    CONSTRAINT request_services_pkey PRIMARY KEY (request_id, service_id),
    CONSTRAINT request_services_request_id_fkey FOREIGN KEY (request_id) REFERENCES service_requests(id) ON DELETE CASCADE,
    CONSTRAINT request_services_service_id_fkey FOREIGN KEY (service_id) REFERENCES services(id) ON DELETE CASCADE
);
CREATE INDEX request_services_service_id_idx ON request_services (service_id);

CREATE TABLE request_sla_results (
    request_id uuid NOT NULL,
    metric_id uuid NOT NULL,
    metric_name text NOT NULL,
    goal_minutes integer NOT NULL,
    elapsed_microseconds bigint NOT NULL,
    CONSTRAINT request_sla_results_pkey PRIMARY KEY (request_id, metric_id),
    CONSTRAINT request_sla_results_request_id_fkey FOREIGN KEY (request_id) REFERENCES service_requests(id) ON DELETE CASCADE,
    CONSTRAINT request_sla_results_elapsed_fits CHECK ((elapsed_microseconds >= 0)),
    CONSTRAINT request_sla_results_goal_fits CHECK (((goal_minutes >= 1) AND (goal_minutes <= 60000)))
);

CREATE TABLE request_tasks (
    id uuid DEFAULT uuidv7() NOT NULL,
    request_id uuid NOT NULL,
    title text NOT NULL,
    team_id uuid,
    assignee_id uuid,
    status text NOT NULL,
    created_by uuid,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    completed_at timestamp with time zone,
    CONSTRAINT request_tasks_pkey PRIMARY KEY (id),
    CONSTRAINT request_tasks_assignee_id_fkey FOREIGN KEY (assignee_id) REFERENCES users(id),
    CONSTRAINT request_tasks_created_by_fkey FOREIGN KEY (created_by) REFERENCES users(id),
    CONSTRAINT request_tasks_request_id_fkey FOREIGN KEY (request_id) REFERENCES service_requests(id) ON DELETE CASCADE,
    CONSTRAINT request_tasks_team_id_fkey FOREIGN KEY (team_id) REFERENCES teams(id) ON DELETE SET NULL (team_id),
    CONSTRAINT request_tasks_are_completed_when_done CHECK (((status = 'DONE'::text) = (completed_at IS NOT NULL))),
    CONSTRAINT request_tasks_status_is_known CHECK ((status = ANY (ARRAY['TODO'::text, 'IN_PROGRESS'::text, 'DONE'::text]))),
    CONSTRAINT request_tasks_title_is_not_blank CHECK ((btrim(title) <> ''::text))
);
CREATE INDEX request_tasks_assignee_id_idx ON request_tasks (assignee_id);
CREATE INDEX request_tasks_created_by_idx ON request_tasks (created_by);
CREATE INDEX request_tasks_request_id_idx ON request_tasks (request_id);
CREATE INDEX request_tasks_team_id_idx ON request_tasks (team_id);

CREATE TABLE request_type_fields (
    id uuid DEFAULT uuidv7() NOT NULL,
    request_type_id uuid NOT NULL,
    label text NOT NULL,
    kind text NOT NULL,
    required boolean NOT NULL,
    options text[] DEFAULT '{}'::text[] NOT NULL,
    "position" integer NOT NULL,
    shown_when_position integer,
    shown_when_option text,
    CONSTRAINT request_type_fields_pkey PRIMARY KEY (id),
    CONSTRAINT request_type_fields_request_type_id_fkey FOREIGN KEY (request_type_id) REFERENCES request_types(id) ON DELETE CASCADE,
    CONSTRAINT request_type_fields_condition_is_whole CHECK (((shown_when_position IS NULL) = (shown_when_option IS NULL))),
    CONSTRAINT request_type_fields_condition_looks_back CHECK (((shown_when_position IS NULL) OR ((shown_when_position >= 0) AND (shown_when_position < "position")))),
    CONSTRAINT request_type_fields_kind_is_known CHECK ((kind = ANY (ARRAY['SHORT_TEXT'::text, 'LONG_TEXT'::text, 'SELECT'::text, 'MULTI_SELECT'::text, 'DATE'::text, 'NUMBER'::text, 'CHECKBOX'::text, 'USER'::text]))),
    CONSTRAINT request_type_fields_options_only_for_select CHECK (((kind = ANY (ARRAY['SELECT'::text, 'MULTI_SELECT'::text])) = (cardinality(options) > 0)))
);
CREATE INDEX request_type_fields_request_type_id ON request_type_fields (request_type_id, "position");

CREATE TABLE request_type_options (
    request_type_id uuid CONSTRAINT request_type_services_request_type_id_not_null NOT NULL,
    option_id uuid CONSTRAINT request_type_services_option_id_not_null NOT NULL,
    CONSTRAINT request_type_options_pkey PRIMARY KEY (request_type_id),
    CONSTRAINT request_type_services_option_id_fkey FOREIGN KEY (option_id) REFERENCES service_options(id),
    CONSTRAINT request_type_services_request_type_id_fkey FOREIGN KEY (request_type_id) REFERENCES request_types(id) ON DELETE CASCADE
);
CREATE INDEX request_type_options_option ON request_type_options (option_id);

CREATE TABLE request_type_sla_goals (
    request_type_id uuid NOT NULL,
    priority text NOT NULL,
    target_minutes integer NOT NULL,
    metric_id uuid NOT NULL,
    CONSTRAINT request_type_sla_goals_pkey PRIMARY KEY (request_type_id, metric_id, priority),
    CONSTRAINT request_type_sla_goals_metric_id_fkey FOREIGN KEY (metric_id) REFERENCES sla_metrics(id) ON DELETE CASCADE,
    CONSTRAINT request_type_sla_goals_request_type_id_fkey FOREIGN KEY (request_type_id) REFERENCES request_types(id) ON DELETE CASCADE,
    CONSTRAINT request_type_sla_goals_priority_is_known CHECK ((priority = ANY (ARRAY['HIGHEST'::text, 'HIGH'::text, 'MEDIUM'::text, 'LOW'::text, 'LOWEST'::text]))),
    CONSTRAINT request_type_sla_goals_target_fits CHECK (((target_minutes >= 1) AND (target_minutes <= 60000)))
);
CREATE INDEX request_type_sla_goals_metric_id_idx ON request_type_sla_goals (metric_id);

CREATE TABLE request_type_tasks (
    id uuid DEFAULT uuidv7() NOT NULL,
    request_type_id uuid NOT NULL,
    "position" integer NOT NULL,
    title text NOT NULL,
    team_id uuid,
    CONSTRAINT request_type_tasks_pkey PRIMARY KEY (id),
    CONSTRAINT request_type_tasks_request_type_id_position_key UNIQUE (request_type_id, "position"),
    CONSTRAINT request_type_tasks_request_type_id_fkey FOREIGN KEY (request_type_id) REFERENCES request_types(id) ON DELETE CASCADE,
    CONSTRAINT request_type_tasks_team_id_fkey FOREIGN KEY (team_id) REFERENCES teams(id) ON DELETE SET NULL (team_id),
    CONSTRAINT request_type_tasks_title_is_not_blank CHECK ((btrim(title) <> ''::text))
);
CREATE INDEX request_type_tasks_team_id_idx ON request_type_tasks (team_id);

CREATE TABLE vendors (
    id uuid NOT NULL,
    name text NOT NULL,
    contact text DEFAULT ''::text NOT NULL,
    CONSTRAINT vendors_pkey PRIMARY KEY (id),
    CONSTRAINT vendors_name_key UNIQUE (name),
    CONSTRAINT vendors_contact_fits CHECK ((char_length(contact) <= 500)),
    CONSTRAINT vendors_name_fits CHECK (((char_length(name) >= 1) AND (char_length(name) <= 100)))
);

CREATE TABLE request_vendors (
    request_id uuid NOT NULL,
    vendor_id uuid NOT NULL,
    reference text DEFAULT ''::text NOT NULL,
    CONSTRAINT request_vendors_pkey PRIMARY KEY (request_id),
    CONSTRAINT request_vendors_request_id_fkey FOREIGN KEY (request_id) REFERENCES service_requests(id) ON DELETE CASCADE,
    CONSTRAINT request_vendors_vendor_id_fkey FOREIGN KEY (vendor_id) REFERENCES vendors(id),
    CONSTRAINT request_vendors_reference_fits CHECK ((char_length(reference) <= 100))
);
CREATE INDEX request_vendors_vendor_id_idx ON request_vendors (vendor_id);

CREATE TABLE request_webhooks (
    id uuid DEFAULT uuidv7() NOT NULL,
    service_id uuid NOT NULL,
    request_type_id uuid NOT NULL,
    name text NOT NULL,
    token_hash text NOT NULL,
    reporter_id uuid NOT NULL,
    created_at timestamp with time zone DEFAULT now() NOT NULL,
    last_received_at timestamp with time zone,
    CONSTRAINT request_webhooks_pkey PRIMARY KEY (id),
    CONSTRAINT request_webhooks_token_hash_key UNIQUE (token_hash),
    CONSTRAINT request_webhooks_reporter_id_fkey FOREIGN KEY (reporter_id) REFERENCES users(id),
    CONSTRAINT request_webhooks_request_type_in_same_service FOREIGN KEY (request_type_id, service_id) REFERENCES request_types(id, service_id),
    CONSTRAINT request_webhooks_service_id_fkey FOREIGN KEY (service_id) REFERENCES services(id) ON DELETE CASCADE
);
CREATE INDEX request_webhooks_reporter_id_idx ON request_webhooks (reporter_id);
CREATE INDEX request_webhooks_request_type_in_same_service_idx ON request_webhooks (request_type_id, service_id);
CREATE INDEX request_webhooks_service_id_idx ON request_webhooks (service_id);

CREATE TABLE retention_policies (
    id boolean DEFAULT true NOT NULL,
    request_years integer NOT NULL,
    attachment_years integer NOT NULL,
    service_file_days integer NOT NULL,
    set_by uuid NOT NULL,
    ended_company_days integer DEFAULT 90 NOT NULL,
    CONSTRAINT retention_policies_pkey PRIMARY KEY (id),
    CONSTRAINT retention_policies_set_by_fkey FOREIGN KEY (set_by) REFERENCES users(id),
    CONSTRAINT retention_policies_attachment_years_in_range CHECK (((attachment_years >= 1) AND (attachment_years <= request_years))),
    CONSTRAINT retention_policies_ended_company_days_in_range CHECK (((ended_company_days >= 0) AND (ended_company_days <= 3650))),
    CONSTRAINT retention_policies_has_one_row CHECK (id),
    CONSTRAINT retention_policies_request_years_in_range CHECK (((request_years >= 1) AND (request_years <= 30))),
    CONSTRAINT retention_policies_service_file_days_in_range CHECK (((service_file_days >= 0) AND (service_file_days <= 3650)))
);
CREATE INDEX retention_policies_set_by_idx ON retention_policies (set_by);

CREATE TABLE satisfaction_ratings (
    request_id uuid NOT NULL,
    rating smallint NOT NULL,
    comment text DEFAULT ''::text NOT NULL,
    rated_at timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT satisfaction_ratings_pkey PRIMARY KEY (request_id),
    CONSTRAINT satisfaction_ratings_request_id_fkey FOREIGN KEY (request_id) REFERENCES service_requests(id) ON DELETE CASCADE,
    CONSTRAINT satisfaction_ratings_rating_is_in_range CHECK (((rating >= 1) AND (rating <= 5)))
);

CREATE TABLE saved_queue_filters (
    id uuid DEFAULT uuidv7() NOT NULL,
    owner_id uuid NOT NULL,
    name text NOT NULL,
    shared boolean NOT NULL,
    service_keys text[] NOT NULL,
    request_type_ids uuid[] NOT NULL,
    statuses text[] NOT NULL,
    priorities text[] NOT NULL,
    assignee_me boolean NOT NULL,
    assignee_unassigned boolean NOT NULL,
    assignee_ids uuid[] NOT NULL,
    sla text NOT NULL,
    work_categories text[] DEFAULT '{}'::text[] NOT NULL,
    search_text text DEFAULT ''::text NOT NULL,
    labels text[] DEFAULT '{}'::text[] NOT NULL,
    reporter_text text DEFAULT ''::text NOT NULL,
    created_within_days integer,
    not_updated_for_days integer,
    queue_order text DEFAULT 'RECENTLY_UPDATED'::text NOT NULL,
    team_ids uuid[] DEFAULT '{}'::uuid[] NOT NULL,
    organization_ids uuid[] DEFAULT '{}'::uuid[] NOT NULL,
    plan_ids uuid[] DEFAULT '{}'::uuid[] NOT NULL,
    CONSTRAINT saved_queue_filters_pkey PRIMARY KEY (id),
    CONSTRAINT saved_queue_filters_owner_id_fkey FOREIGN KEY (owner_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT saved_queue_filters_created_within_days_check CHECK (((created_within_days >= 1) AND (created_within_days <= 365))),
    CONSTRAINT saved_queue_filters_not_updated_for_days_check CHECK (((not_updated_for_days >= 1) AND (not_updated_for_days <= 365))),
    CONSTRAINT saved_queue_filters_priorities_is_known CHECK ((priorities <@ ARRAY['HIGHEST'::text, 'HIGH'::text, 'MEDIUM'::text, 'LOW'::text, 'LOWEST'::text])),
    CONSTRAINT saved_queue_filters_queue_order_is_known CHECK ((queue_order = ANY (ARRAY['RECENTLY_UPDATED'::text, 'LEAST_RECENTLY_UPDATED'::text, 'NEWEST'::text, 'OLDEST'::text, 'PRIORITY'::text, 'ORGANIZATION'::text]))),
    CONSTRAINT saved_queue_filters_sla_is_known CHECK ((sla = ANY (ARRAY['ANY'::text, 'AT_RISK'::text, 'BREACHED'::text]))),
    CONSTRAINT saved_queue_filters_statuses_is_known CHECK ((statuses <@ ARRAY['WAITING_FOR_SUPPORT'::text, 'IN_PROGRESS'::text, 'WAITING_FOR_CUSTOMER'::text, 'WAITING_FOR_VENDOR'::text, 'RESOLVED'::text, 'CLOSED'::text])),
    CONSTRAINT saved_queue_filters_work_categories_is_known CHECK ((work_categories <@ ARRAY['SERVICE_REQUEST'::text, 'INCIDENT'::text, 'PROBLEM'::text, 'CHANGE'::text]))
);
CREATE UNIQUE INDEX saved_queue_filters_owner_name_key ON saved_queue_filters (owner_id, name);

CREATE TABLE service_assets (
    service_id uuid NOT NULL,
    asset_id uuid NOT NULL,
    CONSTRAINT service_assets_pkey PRIMARY KEY (service_id, asset_id),
    CONSTRAINT service_assets_asset_id_fkey FOREIGN KEY (asset_id) REFERENCES assets(id) ON DELETE CASCADE,
    CONSTRAINT service_assets_service_id_fkey FOREIGN KEY (service_id) REFERENCES services(id) ON DELETE CASCADE
);
CREATE INDEX service_assets_asset_id_idx ON service_assets (asset_id);

CREATE TABLE service_email_channels (
    service_id uuid NOT NULL,
    address text NOT NULL,
    request_type_id uuid NOT NULL,
    CONSTRAINT service_email_channels_pkey PRIMARY KEY (service_id),
    CONSTRAINT service_email_channels_request_type_in_same_service FOREIGN KEY (request_type_id, service_id) REFERENCES request_types(id, service_id),
    CONSTRAINT service_email_channels_service_id_fkey FOREIGN KEY (service_id) REFERENCES services(id) ON DELETE CASCADE,
    CONSTRAINT service_email_channels_address_is_lowercase CHECK ((address = lower(address)))
);
CREATE INDEX service_email_channels_request_type_in_same_desk_idx ON service_email_channels (request_type_id, service_id);
CREATE UNIQUE INDEX service_email_channels_address_key ON service_email_channels (address);

CREATE TABLE service_files (
    id uuid NOT NULL,
    service_id uuid NOT NULL,
    title text NOT NULL,
    file_name text NOT NULL,
    content_type text NOT NULL,
    size integer NOT NULL,
    content bytea NOT NULL,
    audience text NOT NULL,
    state text NOT NULL,
    approval_request_id uuid,
    uploader_id uuid NOT NULL,
    uploaded_at timestamp with time zone DEFAULT clock_timestamp() NOT NULL,
    expires_at timestamp with time zone,
    kind text DEFAULT 'OTHER'::text NOT NULL,
    CONSTRAINT service_files_pkey PRIMARY KEY (id),
    CONSTRAINT service_files_approval_request_id_fkey FOREIGN KEY (approval_request_id) REFERENCES service_requests(id) ON DELETE SET NULL,
    CONSTRAINT service_files_service_id_fkey FOREIGN KEY (service_id) REFERENCES services(id) ON DELETE CASCADE,
    CONSTRAINT service_files_uploader_id_fkey FOREIGN KEY (uploader_id) REFERENCES users(id),
    CONSTRAINT service_files_audience_is_known CHECK ((audience = ANY (ARRAY['PUBLIC'::text, 'CONTRACTED'::text, 'CUSTOMERS'::text, 'STAFF'::text]))),
    CONSTRAINT service_files_kind_is_known CHECK ((kind = ANY (ARRAY['DAILY_REPORT'::text, 'MONTHLY_REPORT'::text, 'MANUAL'::text, 'OTHER'::text]))),
    CONSTRAINT service_files_size_check CHECK ((size > 0)),
    CONSTRAINT service_files_state_is_known CHECK ((state = ANY (ARRAY['AWAITING_APPROVAL'::text, 'PUBLISHED'::text, 'DECLINED'::text]))),
    CONSTRAINT service_files_title_check CHECK (((length(title) >= 1) AND (length(title) <= 200)))
);
CREATE INDEX service_files_approval_request_id_idx ON service_files (approval_request_id);
CREATE INDEX service_files_service_id_idx ON service_files (service_id);
CREATE INDEX service_files_uploader_id_idx ON service_files (uploader_id);

CREATE TABLE service_file_customers (
    file_id uuid NOT NULL,
    company_id uuid,
    organization_id uuid,
    CONSTRAINT service_file_customers_company_id_fkey FOREIGN KEY (company_id) REFERENCES customer_companies(id) ON DELETE CASCADE,
    CONSTRAINT service_file_customers_file_id_fkey FOREIGN KEY (file_id) REFERENCES service_files(id) ON DELETE CASCADE,
    CONSTRAINT service_file_customers_organization_id_fkey FOREIGN KEY (organization_id) REFERENCES organizations(id) ON DELETE CASCADE,
    CONSTRAINT service_file_customers_customer_is_one CHECK ((num_nonnulls(company_id, organization_id) = 1))
);
CREATE INDEX service_file_customers_company ON service_file_customers (company_id);
CREATE INDEX service_file_customers_organization ON service_file_customers (organization_id);
CREATE UNIQUE INDEX service_file_customers_key ON service_file_customers (file_id, COALESCE(company_id, organization_id));

CREATE TABLE service_plan_options (
    plan_id uuid NOT NULL,
    option_id uuid NOT NULL,
    CONSTRAINT service_plan_options_pkey PRIMARY KEY (plan_id, option_id),
    CONSTRAINT service_plan_options_option_id_fkey FOREIGN KEY (option_id) REFERENCES service_options(id),
    CONSTRAINT service_plan_options_plan_id_fkey FOREIGN KEY (plan_id) REFERENCES service_plans(id) ON DELETE CASCADE
);
CREATE INDEX service_plan_options_option ON service_plan_options (option_id);

CREATE TABLE sla_metric_goals (
    metric_id uuid NOT NULL,
    priority text NOT NULL,
    target_minutes integer NOT NULL,
    CONSTRAINT sla_metric_goals_pkey PRIMARY KEY (metric_id, priority),
    CONSTRAINT sla_metric_goals_metric_id_fkey FOREIGN KEY (metric_id) REFERENCES sla_metrics(id) ON DELETE CASCADE,
    CONSTRAINT sla_metric_goals_priority_is_known CHECK ((priority = ANY (ARRAY['HIGHEST'::text, 'HIGH'::text, 'MEDIUM'::text, 'LOW'::text, 'LOWEST'::text]))),
    CONSTRAINT sla_metric_goals_target_fits CHECK (((target_minutes >= 1) AND (target_minutes <= 60000)))
);

CREATE TABLE staff_digests (
    user_id uuid NOT NULL,
    send_at time without time zone NOT NULL,
    assigned boolean NOT NULL,
    team_unassigned boolean NOT NULL,
    sla boolean NOT NULL,
    sent_on date,
    CONSTRAINT staff_digests_pkey PRIMARY KEY (user_id),
    CONSTRAINT staff_digests_user_id_fkey FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT staff_digests_have_a_section CHECK ((assigned OR team_unassigned OR sla))
);

CREATE TABLE staff_fields (
    id uuid DEFAULT uuidv7() NOT NULL,
    service_id uuid NOT NULL,
    label text NOT NULL,
    kind text NOT NULL,
    options text[] DEFAULT '{}'::text[] NOT NULL,
    "position" integer NOT NULL,
    CONSTRAINT staff_fields_pkey PRIMARY KEY (id),
    CONSTRAINT staff_fields_service_id_label_key UNIQUE (service_id, label) DEFERRABLE INITIALLY DEFERRED,
    CONSTRAINT staff_fields_service_id_fkey FOREIGN KEY (service_id) REFERENCES services(id) ON DELETE CASCADE,
    CONSTRAINT staff_fields_kind_is_known CHECK ((kind = ANY (ARRAY['SHORT_TEXT'::text, 'LONG_TEXT'::text, 'SELECT'::text, 'MULTI_SELECT'::text, 'DATE'::text, 'NUMBER'::text, 'CHECKBOX'::text, 'USER'::text])))
);

CREATE TABLE staff_field_values (
    request_id uuid NOT NULL,
    field_id uuid NOT NULL,
    value text NOT NULL,
    CONSTRAINT staff_field_values_pkey PRIMARY KEY (request_id, field_id),
    CONSTRAINT staff_field_values_field_id_fkey FOREIGN KEY (field_id) REFERENCES staff_fields(id) ON DELETE CASCADE,
    CONSTRAINT staff_field_values_request_id_fkey FOREIGN KEY (request_id) REFERENCES service_requests(id) ON DELETE CASCADE
);
CREATE INDEX staff_field_values_field_id_idx ON staff_field_values (field_id);

CREATE TABLE team_digests (
    team_id uuid NOT NULL,
    sent_on date NOT NULL,
    CONSTRAINT team_digests_pkey PRIMARY KEY (team_id),
    CONSTRAINT team_digests_team_id_fkey FOREIGN KEY (team_id) REFERENCES teams(id) ON DELETE CASCADE
);

CREATE TABLE team_members (
    team_id uuid NOT NULL,
    user_id uuid NOT NULL,
    CONSTRAINT team_members_pkey PRIMARY KEY (team_id, user_id),
    CONSTRAINT team_members_team_id_fkey FOREIGN KEY (team_id) REFERENCES teams(id) ON DELETE CASCADE,
    CONSTRAINT team_members_user_id_fkey FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);
CREATE INDEX team_members_user_id_idx ON team_members (user_id);

CREATE TABLE work_logs (
    id uuid DEFAULT uuidv7() NOT NULL,
    request_id uuid NOT NULL,
    author_id uuid NOT NULL,
    minutes integer NOT NULL,
    worked_on date NOT NULL,
    note text NOT NULL,
    CONSTRAINT work_logs_pkey PRIMARY KEY (id),
    CONSTRAINT work_logs_author_id_fkey FOREIGN KEY (author_id) REFERENCES users(id),
    CONSTRAINT work_logs_request_id_fkey FOREIGN KEY (request_id) REFERENCES service_requests(id) ON DELETE CASCADE,
    CONSTRAINT work_logs_minutes_fit_a_day CHECK (((minutes >= 1) AND (minutes <= 1440)))
);
CREATE INDEX work_logs_author_id_idx ON work_logs (author_id);
CREATE INDEX work_logs_request_id_idx ON work_logs (request_id);
CREATE INDEX work_logs_worked_on_idx ON work_logs (worked_on);

CREATE TABLE workflow_status_approvers (
    status_id uuid NOT NULL,
    user_id uuid NOT NULL,
    CONSTRAINT workflow_status_approvers_pkey PRIMARY KEY (status_id, user_id),
    CONSTRAINT workflow_status_approvers_status_id_fkey FOREIGN KEY (status_id) REFERENCES workflow_statuses(id) ON DELETE CASCADE,
    CONSTRAINT workflow_status_approvers_user_id_fkey FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);
CREATE INDEX workflow_status_approvers_user_id_idx ON workflow_status_approvers (user_id);

CREATE TABLE workflow_transitions (
    service_id uuid NOT NULL,
    from_status_id uuid NOT NULL,
    to_status_id uuid NOT NULL,
    CONSTRAINT workflow_transitions_pkey PRIMARY KEY (from_status_id, to_status_id),
    CONSTRAINT workflow_transitions_from_status_id_service_id_fkey FOREIGN KEY (from_status_id, service_id) REFERENCES workflow_statuses(id, service_id) ON DELETE CASCADE,
    CONSTRAINT workflow_transitions_to_status_id_service_id_fkey FOREIGN KEY (to_status_id, service_id) REFERENCES workflow_statuses(id, service_id) ON DELETE CASCADE,
    CONSTRAINT workflow_transitions_move_somewhere CHECK ((from_status_id <> to_status_id))
);
CREATE INDEX workflow_transitions_from_status_id_service_id_idx ON workflow_transitions (from_status_id, service_id);
CREATE INDEX workflow_transitions_service ON workflow_transitions (service_id);
CREATE INDEX workflow_transitions_to_status_id_service_id_idx ON workflow_transitions (to_status_id, service_id);

INSERT INTO departments (name, administers_system) VALUES ('システム管理部', true);

INSERT INTO department_calendars (department_id, time_zone)
SELECT id, 'Asia/Tokyo' FROM departments WHERE administers_system;

INSERT INTO department_working_hours (department_id, day_of_week, start_time, end_time)
SELECT d.id, w.day, TIME '09:00', TIME '18:00'
FROM departments d
CROSS JOIN (VALUES ('MONDAY'), ('TUESDAY'), ('WEDNESDAY'), ('THURSDAY'), ('FRIDAY')) AS w (day)
WHERE d.administers_system;

INSERT INTO users (id, email, display_name, role, deactivated_at)
VALUES ('00000000-0000-4000-8000-000000000001', 'migration@localhost.invalid', '旧システムから移行', 'CUSTOMER', now());

INSERT INTO assistant_settings DEFAULT VALUES;

INSERT INTO branding (name) VALUES ('サービスデスク');
