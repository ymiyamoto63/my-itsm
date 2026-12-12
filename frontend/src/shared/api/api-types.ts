interface Schemas {
  "com.example.backend.alerting.alert.web.AlertController.AlertResponse": {
    acknowledgedAt?: string | null
    acknowledgedBy?: Schemas["com.example.backend.alerting.alert.web.AlertController.Person"] | null
    closedAt?: string | null
    closedBy?: Schemas["com.example.backend.alerting.alert.web.AlertController.Person"] | null
    createdAt: string
    details: string
    escalations: number
    id: string
    itService: string
    key?: string | null
    lastOccurredAt: string
    occurrences: number
    priority: "HIGHEST" | "HIGH" | "MEDIUM" | "LOW" | "LOWEST"
    request?: string | null
    responder?: Schemas["com.example.backend.alerting.alert.web.AlertController.Person"] | null
    status: "OPEN" | "ACKNOWLEDGED" | "CLOSED"
    summary: string
  }
  "com.example.backend.alerting.alert.web.AlertController.Person": {
    displayName: string
    id: string
  }
  "com.example.backend.alerting.alert.web.AlertController.RequestBodyOfAlert": {
    requestTypeId: string
  }
  "com.example.backend.alerting.alert.web.AlertIntakeController.AlertBody": {
    details?: string | null
    key?: string | null
    priority?: string | null
    resolved?: boolean | null
    summary: string
  }
  "com.example.backend.alerting.alert.web.AlertIntakeController.OutcomeResponse": {
    alert?: string | null
    outcome: "CREATED" | "DEDUPLICATED" | "CLOSED" | "IGNORED"
  }
  "com.example.backend.alerting.alert.web.AlertIntegrationController.CreatedResponse": {
    integration: Schemas["com.example.backend.alerting.alert.web.AlertIntegrationController.IntegrationResponse"]
    url: string
  }
  "com.example.backend.alerting.alert.web.AlertIntegrationController.IntegrationBody": {
    name: string
  }
  "com.example.backend.alerting.alert.web.AlertIntegrationController.IntegrationResponse": {
    createdAt: string
    id: string
    lastReceivedAt?: string | null
    name: string
  }
  "com.example.backend.alerting.alert.web.EscalationController.EscalationBody": {
    steps: (Schemas["com.example.backend.alerting.alert.web.EscalationController.StepBody"])[]
  }
  "com.example.backend.alerting.alert.web.EscalationController.EscalationResponse": {
    steps: (Schemas["com.example.backend.alerting.alert.web.EscalationController.StepResponse"])[]
  }
  "com.example.backend.alerting.alert.web.EscalationController.Person": {
    displayName: string
    id: string
  }
  "com.example.backend.alerting.alert.web.EscalationController.StepBody": {
    afterMinutes: number
    target: "NEXT_ON_CALL" | "ADMINS" | "USER"
    userId?: string | null
  }
  "com.example.backend.alerting.alert.web.EscalationController.StepResponse": {
    afterMinutes: number
    target: "NEXT_ON_CALL" | "ADMINS" | "USER"
    user?: Schemas["com.example.backend.alerting.alert.web.EscalationController.Person"] | null
  }
  "com.example.backend.alerting.oncall.web.OnCallController.OverrideBody": {
    endsAt: string
    startsAt: string
    userId: string
  }
  "com.example.backend.alerting.oncall.web.OnCallController.OverrideResponse": {
    endsAt: string
    startsAt: string
    user: Schemas["com.example.backend.alerting.oncall.web.OnCallController.Person"]
  }
  "com.example.backend.alerting.oncall.web.OnCallController.Person": {
    displayName: string
    id: string
  }
  "com.example.backend.alerting.oncall.web.OnCallController.RotationBody": {
    firstHandoff: string
    memberIds: (string)[]
    overrides: (Schemas["com.example.backend.alerting.oncall.web.OnCallController.OverrideBody"])[]
    shiftDays: number
  }
  "com.example.backend.alerting.oncall.web.OnCallController.RotationResponse": {
    firstHandoff: string
    members: (Schemas["com.example.backend.alerting.oncall.web.OnCallController.Person"])[]
    overrides: (Schemas["com.example.backend.alerting.oncall.web.OnCallController.OverrideResponse"])[]
    shiftDays: number
  }
  "com.example.backend.alerting.oncall.web.OnCallController.ScheduleResponse": {
    rotation?: Schemas["com.example.backend.alerting.oncall.web.OnCallController.RotationResponse"] | null
    timeline: (Schemas["com.example.backend.alerting.oncall.web.OnCallController.ShiftResponse"])[]
    zone: string
  }
  "com.example.backend.alerting.oncall.web.OnCallController.ShiftResponse": {
    endsAt: string
    override: boolean
    startsAt: string
    user?: Schemas["com.example.backend.alerting.oncall.web.OnCallController.Person"] | null
  }
  "com.example.backend.analytics.audit.web.AuditLogController.ActorResponse": {
    displayName: string
    id: string
  }
  "com.example.backend.analytics.audit.web.AuditLogController.EntryResponse": {
    action: "USER_INVITED" | "ACCOUNT_CHANGED" | "SIGN_UP_CHANGED" | "ASSISTANT_CHANGED" | "SERVICE_DESK_RENAMED" | "BRAND_COLOR_CHANGED" | "LOGO_CHANGED" | "LOGO_REMOVED" | "CUSTOMER_COMPANY_CREATED" | "CUSTOMER_COMPANY_RENAMED" | "CUSTOMER_COMPANY_DELETED" | "DEPARTMENT_CREATED" | "DEPARTMENT_CHANGED" | "DEPARTMENT_DELETED" | "DEPARTMENT_DOCUMENT_ADDED" | "DEPARTMENT_DOCUMENT_DELETED" | "ORGANIZATION_CREATED" | "ORGANIZATION_RENAMED" | "ORGANIZATION_DELETED" | "ORGANIZATION_MOVED" | "ORGANIZATION_MEMBER_ADDED" | "ORGANIZATION_MEMBER_REMOVED" | "SERVICE_CREATED" | "SERVICE_DETAILS_CHANGED" | "PORTAL_CHANGED" | "CALENDAR_CHANGED" | "REQUEST_TYPE_CREATED" | "REQUEST_TYPE_CHANGED" | "REQUEST_TYPE_DELETED" | "EMAIL_CHANNEL_CHANGED" | "EMAIL_CHANNEL_DELETED" | "WEBHOOK_CREATED" | "WEBHOOK_DELETED" | "ON_CALL_CHANGED" | "ON_CALL_DELETED" | "ALERT_INTEGRATION_CREATED" | "ALERT_INTEGRATION_DELETED" | "ESCALATION_CHANGED" | "TEAM_CREATED" | "TEAM_CHANGED" | "TEAM_DELETED" | "STAFF_FIELDS_CHANGED" | "SLA_METRICS_CHANGED" | "WORKFLOW_CHANGED" | "SLA_GOALS_CHANGED" | "CUSTOMER_NOTICE_CHANGED" | "CUSTOMER_NOTICE_RESET" | "AUTOMATION_RULE_CREATED" | "AUTOMATION_RULE_CHANGED" | "AUTOMATION_RULE_DELETED" | "ASSET_TYPE_CREATED" | "ASSET_TYPE_CHANGED" | "ASSET_TYPE_DELETED" | "ANNOUNCEMENT_CREATED" | "ANNOUNCEMENT_CHANGED" | "ANNOUNCEMENT_DELETED" | "ANNOUNCEMENT_NOTIFIED" | "SERVICE_CHANGED" | "CONTRACT_CREATED" | "CONTRACT_CHANGED" | "CONTRACT_DELETED" | "PAST_REQUESTS_IMPORTED" | "MONTHLY_REPORT_CHANGED" | "CHANGE_FREEZE_ADDED" | "CHANGE_FREEZE_REMOVED" | "VENDOR_ADDED" | "VENDOR_CHANGED" | "VENDOR_REMOVED" | "RECURRING_WORK_ADDED" | "RECURRING_WORK_CHANGED" | "RECURRING_WORK_REMOVED" | "MAINTENANCE_WINDOWS_CHANGED" | "RETENTION_CHANGED" | "LEGAL_HOLD_PLACED" | "LEGAL_HOLD_LIFTED" | "DATA_PURGED"
    actor: Schemas["com.example.backend.analytics.audit.web.AuditLogController.ActorResponse"]
    changes: (Schemas["com.example.backend.shared.domain.SettingChange"])[]
    id: string
    occurredAt: string
    subject: string
  }
  "com.example.backend.analytics.audit.web.AuditLogController.PageResponse": {
    entries: (Schemas["com.example.backend.analytics.audit.web.AuditLogController.EntryResponse"])[]
    next?: string | null
  }
  "com.example.backend.analytics.monthlyreport.web.MonthlyReportController.RecipientResponse": {
    displayName: string
    id: string
  }
  "com.example.backend.analytics.monthlyreport.web.MonthlyReportController.ScheduleBody": {
    recipientIds: (string)[]
    sendDay: number
  }
  "com.example.backend.analytics.monthlyreport.web.MonthlyReportController.ScheduleResponse": {
    recipients: (Schemas["com.example.backend.analytics.monthlyreport.web.MonthlyReportController.RecipientResponse"])[]
    sendDay: number
  }
  "com.example.backend.analytics.monthlyreport.web.MonthlyReportController.SettingResponse": {
    candidates: (Schemas["com.example.backend.analytics.monthlyreport.web.MonthlyReportController.RecipientResponse"])[]
    schedule?: Schemas["com.example.backend.analytics.monthlyreport.web.MonthlyReportController.ScheduleResponse"] | null
  }
  "com.example.backend.analytics.report.domain.ChangeOutcome": {
    changes: number
    failed: number
    partlySucceeded: number
    succeeded: number
  }
  "com.example.backend.analytics.report.domain.FirstContact": {
    resolved: number
    resolvedAtFirstContact: number
  }
  "com.example.backend.analytics.report.domain.ItServiceReport.CategoryCount": {
    category: "SERVICE_REQUEST" | "INCIDENT" | "PROBLEM" | "CHANGE"
    total: number
  }
  "com.example.backend.analytics.report.domain.ItServiceReport.Day": {
    created: number
    date: string
    resolved: number
  }
  "com.example.backend.analytics.report.domain.ItServiceReport.SlaResult": {
    breached: number
    met: number
    metric: string
  }
  "com.example.backend.analytics.report.domain.ItServiceReport.TypeCount": {
    name: string
    total: number
  }
  "com.example.backend.analytics.report.domain.ResponseSpeed": {
    meanMinutesToResolve?: number | null
    meanMinutesToRespond?: number | null
    resolved: number
    responded: number
  }
  "com.example.backend.analytics.report.web.CustomerReportResponse": {
    contracts: (Schemas["com.example.backend.analytics.report.web.CustomerReportResponse.ContractItem"])[]
    from: string
    to: string
  }
  "com.example.backend.analytics.report.web.CustomerReportResponse.AvailabilityItem": {
    downtimeMinutes: number
    met?: boolean | null
    percent: number
    target?: number | null
  }
  "com.example.backend.analytics.report.web.CustomerReportResponse.ContractItem": {
    availability?: Schemas["com.example.backend.analytics.report.web.CustomerReportResponse.AvailabilityItem"] | null
    created: number
    id: string
    party: Schemas["com.example.backend.analytics.report.web.CustomerReportResponse.Party"]
    planName: string
    ratings: (number)[]
    resolved: number
    serviceName: string
    sla: (Schemas["com.example.backend.analytics.report.domain.ItServiceReport.SlaResult"])[]
  }
  "com.example.backend.analytics.report.web.CustomerReportResponse.Party": {
    id: string
    kind: "ORGANIZATION" | "COMPANY"
    name: string
  }
  "com.example.backend.analytics.report.web.ReportResponse": {
    byAssignee: (Schemas["com.example.backend.analytics.report.web.ReportResponse.AssigneeItem"])[]
    byRequestType: (Schemas["com.example.backend.analytics.report.domain.ItServiceReport.TypeCount"])[]
    byWorkCategory: (Schemas["com.example.backend.analytics.report.domain.ItServiceReport.CategoryCount"])[]
    changes: Schemas["com.example.backend.analytics.report.domain.ChangeOutcome"]
    days: (Schemas["com.example.backend.analytics.report.domain.ItServiceReport.Day"])[]
    firstContact: Schemas["com.example.backend.analytics.report.domain.FirstContact"]
    ratings: (number)[]
    sla: (Schemas["com.example.backend.analytics.report.domain.ItServiceReport.SlaResult"])[]
    speed: Schemas["com.example.backend.analytics.report.domain.ResponseSpeed"]
  }
  "com.example.backend.analytics.report.web.ReportResponse.AssigneeItem": {
    assignee?: Schemas["com.example.backend.analytics.report.web.ReportResponse.Person"] | null
    open: number
    total: number
  }
  "com.example.backend.analytics.report.web.ReportResponse.Person": {
    displayName: string
    id: string
  }
  "com.example.backend.analytics.worklog.web.WorkLogController.LogBody": {
    minutes: number
    note: string
    workedOn: string
  }
  "com.example.backend.analytics.worklog.web.WorkLogController.LogResponse": {
    author: Schemas["com.example.backend.analytics.worklog.web.WorkLogController.Person"]
    changeable: boolean
    id: string
    minutes: number
    note: string
    workedOn: string
  }
  "com.example.backend.analytics.worklog.web.WorkLogController.Person": {
    displayName: string
    id: string
  }
  "com.example.backend.analytics.worklog.web.WorkLogController.PersonTotalResponse": {
    entries: number
    minutes: number
    person: Schemas["com.example.backend.analytics.worklog.web.WorkLogController.Person"]
  }
  "com.example.backend.analytics.worklog.web.WorkLogController.ReportResponse": {
    people: (Schemas["com.example.backend.analytics.worklog.web.WorkLogController.PersonTotalResponse"])[]
    requests: (Schemas["com.example.backend.analytics.worklog.web.WorkLogController.RequestTotalResponse"])[]
    totalMinutes: number
  }
  "com.example.backend.analytics.worklog.web.WorkLogController.RequestLogsResponse": {
    entries: (Schemas["com.example.backend.analytics.worklog.web.WorkLogController.LogResponse"])[]
    totalMinutes: number
  }
  "com.example.backend.analytics.worklog.web.WorkLogController.RequestTotalResponse": {
    key: string
    minutes: number
    summary: string
  }
  "com.example.backend.configuration.asset.domain.AssetAttribute": {
    name: string
    value: string
  }
  "com.example.backend.configuration.asset.web.AssetImportController.ImportBody": {
    rows: (Schemas["com.example.backend.configuration.asset.web.AssetImportController.Row"])[]
  }
  "com.example.backend.configuration.asset.web.AssetImportController.ImportResponse": {
    imported: number
    problems: (Schemas["com.example.backend.configuration.asset.web.AssetImportController.ProblemResponse"])[]
    rows: number
  }
  "com.example.backend.configuration.asset.web.AssetImportController.ProblemResponse": {
    problem: "UNKNOWN_TYPE" | "NAME_MISSING" | "NAME_TOO_LONG" | "TWO_CUSTOMERS" | "UNKNOWN_CUSTOMER" | "UNKNOWN_ATTRIBUTE" | "VALUE_TOO_LONG" | "UNKNOWN_OWNER" | "OWNER_OUTSIDE_CUSTOMER" | "DUPLICATE_IN_FILE" | "NAME_TAKEN"
    row: number
  }
  "com.example.backend.configuration.asset.web.AssetImportController.Row": {
    attributes: Record<string, string>
    company: string
    name: string
    organization: string
    owner: string
    type: string
  }
  "com.example.backend.configuration.asset.web.AssetRelationController.RelationBody": {
    kind: "DEPENDS_ON" | "RUNS_ON" | "PART_OF"
    targetId: string
  }
  "com.example.backend.configuration.asset.web.AssetRelationController.RelationResponse": {
    from: Schemas["com.example.backend.configuration.asset.web.AssetRelationController.Target"]
    id: string
    kind: "DEPENDS_ON" | "RUNS_ON" | "PART_OF"
    to: Schemas["com.example.backend.configuration.asset.web.AssetRelationController.Target"]
  }
  "com.example.backend.configuration.asset.web.AssetRelationController.Target": {
    id: string
    name: string
    typeName: string
  }
  "com.example.backend.configuration.asset.web.AssetRequest": {
    attributes: Record<string, string>
    customer?: Schemas["com.example.backend.configuration.asset.web.AssetRequest.Customer"] | null
    name: string
    owner?: string | null
    typeId: string
  }
  "com.example.backend.configuration.asset.web.AssetRequest.Customer": {
    id: string
    kind: "ORGANIZATION" | "COMPANY"
  }
  "com.example.backend.configuration.asset.web.AssetResponse": {
    attributes: (Schemas["com.example.backend.configuration.asset.domain.AssetAttribute"])[]
    createdAt: string
    customer?: Schemas["com.example.backend.platform.organization.domain.CustomerScope"] | null
    id: string
    name: string
    owner?: Schemas["com.example.backend.configuration.asset.web.AssetResponse.Owner"] | null
    type: Schemas["com.example.backend.configuration.asset.web.AssetResponse.Type"]
    updatedAt: string
  }
  "com.example.backend.configuration.asset.web.AssetResponse.Owner": {
    displayName: string
    email: string
    id: string
  }
  "com.example.backend.configuration.asset.web.AssetResponse.Type": {
    id: string
    name: string
  }
  "com.example.backend.configuration.asset.web.AssetTypeBody": {
    attributes: (string)[]
    name: string
  }
  "com.example.backend.configuration.asset.web.AssetTypeResponse": {
    attributes: (string)[]
    id: string
    name: string
  }
  "com.example.backend.configuration.asset.web.ImpactController.AffectedService": {
    id: string
    name: string
    tier: "TIER_1" | "TIER_2" | "TIER_3" | "TIER_4"
  }
  "com.example.backend.configuration.asset.web.ImpactController.DependentAsset": {
    distance: number
    id: string
    name: string
    typeName: string
  }
  "com.example.backend.configuration.asset.web.ImpactController.ImpactResponse": {
    assets: (Schemas["com.example.backend.configuration.asset.web.ImpactController.DependentAsset"])[]
    services: (Schemas["com.example.backend.configuration.asset.web.ImpactController.AffectedService"])[]
    truncated: boolean
  }
  "com.example.backend.configuration.asset.web.MyAssetController.MyAssetResponse": {
    attributes: (Schemas["com.example.backend.configuration.asset.domain.AssetAttribute"])[]
    customer?: Schemas["com.example.backend.platform.organization.domain.CustomerScope"] | null
    id: string
    name: string
    typeName: string
    userName?: string | null
  }
  "com.example.backend.configuration.asset.web.ServiceAssetController.AssetsBody": {
    assetIds: (string)[]
  }
  "com.example.backend.configuration.asset.web.ServiceAssetController.SupportedService": {
    id: string
    name: string
    tier: "TIER_1" | "TIER_2" | "TIER_3" | "TIER_4"
  }
  "com.example.backend.configuration.asset.web.ServiceAssetController.SupportingAsset": {
    id: string
    name: string
    typeName: string
  }
  "com.example.backend.configuration.contract.web.ContractController.ContractResponse": {
    endsOn?: string | null
    id: string
    options: (Schemas["com.example.backend.configuration.contract.web.ContractController.OptionRef"])[]
    party: Schemas["com.example.backend.configuration.contract.web.ContractController.PartyRef"]
    plan: Schemas["com.example.backend.configuration.contract.web.ContractController.PlanRef"]
    service: Schemas["com.example.backend.configuration.contract.web.ContractController.ServiceRef"]
    startsOn: string
  }
  "com.example.backend.configuration.contract.web.ContractController.NewContractBody": {
    companyId?: string | null
    endsOn?: string | null
    optionIds?: (string)[] | null
    organizationId?: string | null
    planId?: string | null
    serviceId: string
    startsOn: string
  }
  "com.example.backend.configuration.contract.web.ContractController.OptionRef": {
    added: boolean
    description: string
    id: string
    name: string
  }
  "com.example.backend.configuration.contract.web.ContractController.PartyRef": {
    id: string
    kind: "ORGANIZATION" | "COMPANY"
    name: string
  }
  "com.example.backend.configuration.contract.web.ContractController.PartyResponse": {
    id: string
    kind: "ORGANIZATION" | "COMPANY"
    name: string
  }
  "com.example.backend.configuration.contract.web.ContractController.PeriodBody": {
    endsOn?: string | null
    startsOn: string
  }
  "com.example.backend.configuration.contract.web.ContractController.PlanRef": {
    description: string
    id: string
    name: string
  }
  "com.example.backend.configuration.contract.web.ContractController.ServiceRef": {
    id: string
    name: string
  }
  "com.example.backend.configuration.contract.web.ContractController.TermsBody": {
    optionIds: (string)[]
    planId: string
  }
  "com.example.backend.configuration.contract.web.RequestTypeOptionController.OptionBody": {
    optionId?: string | null
  }
  "com.example.backend.configuration.contract.web.RequestTypeOptionController.OptionRef": {
    id: string
    name: string
  }
  "com.example.backend.configuration.contract.web.RequestTypeOptionController.TypeOptionResponse": {
    option?: Schemas["com.example.backend.configuration.contract.web.RequestTypeOptionController.OptionRef"] | null
  }
  "com.example.backend.configuration.servicecatalog.web.ServiceCatalogController.Person": {
    displayName: string
    id: string
  }
  "com.example.backend.configuration.servicecatalog.web.ServiceCatalogController.ServiceResponse": {
    description: string
    id: string
    key: string
    name: string
    owners: (Schemas["com.example.backend.configuration.servicecatalog.web.ServiceCatalogController.Person"])[]
    tier: "TIER_1" | "TIER_2" | "TIER_3" | "TIER_4"
  }
  "com.example.backend.configuration.servicecatalog.web.ServiceCatalogController.TierBody": {
    tier: "TIER_1" | "TIER_2" | "TIER_3" | "TIER_4"
  }
  "com.example.backend.configuration.servicecatalog.web.ServiceOfferingController.CatalogPlanResponse": {
    id: string
    name: string
    serviceName: string
  }
  "com.example.backend.configuration.servicecatalog.web.ServiceOfferingController.OfferingResponse": {
    options: (Schemas["com.example.backend.configuration.servicecatalog.web.ServiceOfferingController.OptionResponse"])[]
    plans: (Schemas["com.example.backend.configuration.servicecatalog.web.ServiceOfferingController.PlanResponse"])[]
  }
  "com.example.backend.configuration.servicecatalog.web.ServiceOfferingController.OptionBody": {
    description: string
    name: string
  }
  "com.example.backend.configuration.servicecatalog.web.ServiceOfferingController.OptionResponse": {
    description: string
    id: string
    name: string
  }
  "com.example.backend.configuration.servicecatalog.web.ServiceOfferingController.OrderBody": {
    planIds: (string)[]
  }
  "com.example.backend.configuration.servicecatalog.web.ServiceOfferingController.PlanBody": {
    availabilityTarget?: number | null
    description: string
    name: string
    optionIds: (string)[]
  }
  "com.example.backend.configuration.servicecatalog.web.ServiceOfferingController.PlanResponse": {
    availabilityTarget?: number | null
    description: string
    id: string
    name: string
    optionIds: (string)[]
  }
  "com.example.backend.integration.assistant.application.AssistantStatus": {
    connected: boolean
    enabled: boolean
  }
  "com.example.backend.integration.assistant.web.AssistantController.Context": {
    itService?: string | null
    key: string
    kind: "REQUEST" | "ARTICLE" | "ASSET" | "ALERT"
  }
  "com.example.backend.integration.assistant.web.AssistantController.Question": {
    context?: Schemas["com.example.backend.integration.assistant.web.AssistantController.Context"] | null
    history: (Schemas["com.example.backend.integration.assistant.web.AssistantController.Turn"])[]
    text: string
  }
  "com.example.backend.integration.assistant.web.AssistantController.Setting": {
    enabled: boolean
  }
  "com.example.backend.integration.assistant.web.AssistantController.Turn": {
    from: "USER" | "ASSISTANT"
    text: string
  }
  "com.example.backend.integration.automation.web.RuleBody": {
    actions: (Schemas["com.example.backend.integration.automation.web.RuleBody.AddLabel"] | Schemas["com.example.backend.integration.automation.web.RuleBody.Assign"] | Schemas["com.example.backend.integration.automation.web.RuleBody.Chat"] | Schemas["com.example.backend.integration.automation.web.RuleBody.Comment"] | Schemas["com.example.backend.integration.automation.web.RuleBody.HandOver"] | Schemas["com.example.backend.integration.automation.web.RuleBody.MoveTo"] | Schemas["com.example.backend.integration.automation.web.RuleBody.Notify"] | Schemas["com.example.backend.integration.automation.web.RuleBody.RemoveLabel"] | Schemas["com.example.backend.integration.automation.web.RuleBody.SetPriority"] | Schemas["com.example.backend.integration.automation.web.RuleBody.Webhook"])[]
    conditions: Schemas["com.example.backend.integration.automation.web.RuleBody.ConditionsBody"]
    delayAmount?: number | null
    delayUnit?: "MINUTES" | "WORKING_MINUTES" | "BUSINESS_DAYS" | null
    enabled: boolean
    name: string
    trigger: "REQUEST_CREATED" | "STATUS_CHANGED" | "CUSTOMER_REPLIED" | "COMMENT_ADDED" | "PRIORITY_CHANGED" | "ASSIGNEE_CHANGED" | "REQUEST_IDLE" | "STATUS_UNCHANGED" | "SLA_NEARLY_BREACHED"
  }
  "com.example.backend.integration.automation.web.RuleBody.ActionBody": {
    type: string
  }
  "com.example.backend.integration.automation.web.RuleBody.AddLabel": Schemas["com.example.backend.integration.automation.web.RuleBody.ActionBody"] & {
    label: string
    type: "ADD_LABEL"
  }
  "com.example.backend.integration.automation.web.RuleBody.Assign": Schemas["com.example.backend.integration.automation.web.RuleBody.ActionBody"] & {
    assignee?: string | null
    type: "ASSIGN"
  }
  "com.example.backend.integration.automation.web.RuleBody.Chat": Schemas["com.example.backend.integration.automation.web.RuleBody.ActionBody"] & {
    message: string
    service: "SLACK" | "TEAMS"
    type: "CHAT"
    url: string
  }
  "com.example.backend.integration.automation.web.RuleBody.Comment": Schemas["com.example.backend.integration.automation.web.RuleBody.ActionBody"] & {
    body: string
    internal: boolean
    type: "COMMENT"
  }
  "com.example.backend.integration.automation.web.RuleBody.ConditionsBody": {
    assignee: "ANY" | "ASSIGNED" | "UNASSIGNED"
    labels: (string)[]
    priorities: ("HIGHEST" | "HIGH" | "MEDIUM" | "LOW" | "LOWEST")[]
    requestTypes: (string)[]
    statuses: (string)[]
    workCategories: ("SERVICE_REQUEST" | "INCIDENT" | "PROBLEM" | "CHANGE")[]
  }
  "com.example.backend.integration.automation.web.RuleBody.HandOver": Schemas["com.example.backend.integration.automation.web.RuleBody.ActionBody"] & {
    team: string
    type: "HAND_OVER"
  }
  "com.example.backend.integration.automation.web.RuleBody.MoveTo": Schemas["com.example.backend.integration.automation.web.RuleBody.ActionBody"] & {
    status: string
    type: "MOVE_TO"
  }
  "com.example.backend.integration.automation.web.RuleBody.Notify": Schemas["com.example.backend.integration.automation.web.RuleBody.ActionBody"] & {
    address?: string | null
    body: string
    recipient: "REPORTER" | "ASSIGNEE" | "ADDRESS"
    subject: string
    type: "NOTIFY"
  }
  "com.example.backend.integration.automation.web.RuleBody.RemoveLabel": Schemas["com.example.backend.integration.automation.web.RuleBody.ActionBody"] & {
    label: string
    type: "REMOVE_LABEL"
  }
  "com.example.backend.integration.automation.web.RuleBody.SetPriority": Schemas["com.example.backend.integration.automation.web.RuleBody.ActionBody"] & {
    priority: "HIGHEST" | "HIGH" | "MEDIUM" | "LOW" | "LOWEST"
    type: "SET_PRIORITY"
  }
  "com.example.backend.integration.automation.web.RuleBody.Webhook": Schemas["com.example.backend.integration.automation.web.RuleBody.ActionBody"] & {
    type: "WEBHOOK"
    url: string
  }
  "com.example.backend.integration.automation.web.RuleResponse": {
    actions: (Schemas["com.example.backend.integration.automation.web.RuleBody.AddLabel"] | Schemas["com.example.backend.integration.automation.web.RuleBody.Assign"] | Schemas["com.example.backend.integration.automation.web.RuleBody.Chat"] | Schemas["com.example.backend.integration.automation.web.RuleBody.Comment"] | Schemas["com.example.backend.integration.automation.web.RuleBody.HandOver"] | Schemas["com.example.backend.integration.automation.web.RuleBody.MoveTo"] | Schemas["com.example.backend.integration.automation.web.RuleBody.Notify"] | Schemas["com.example.backend.integration.automation.web.RuleBody.RemoveLabel"] | Schemas["com.example.backend.integration.automation.web.RuleBody.SetPriority"] | Schemas["com.example.backend.integration.automation.web.RuleBody.Webhook"])[]
    conditions: Schemas["com.example.backend.integration.automation.web.RuleBody.ConditionsBody"]
    delayAmount?: number | null
    delayUnit?: "MINUTES" | "WORKING_MINUTES" | "BUSINESS_DAYS" | null
    enabled: boolean
    id: string
    name: string
    trigger: "REQUEST_CREATED" | "STATUS_CHANGED" | "CUSTOMER_REPLIED" | "COMMENT_ADDED" | "PRIORITY_CHANGED" | "ASSIGNEE_CHANGED" | "REQUEST_IDLE" | "STATUS_UNCHANGED" | "SLA_NEARLY_BREACHED"
  }
  "com.example.backend.integration.automation.web.RunResponse": {
    at: string
    detail: string
    outcome: "SUCCEEDED" | "FAILED"
    requestKey: string
  }
  "com.example.backend.integration.digest.web.DigestController.DigestResponse": {
    setting?: Schemas["com.example.backend.integration.digest.web.DigestController.SettingResponse"] | null
  }
  "com.example.backend.integration.digest.web.DigestController.SettingBody": {
    assigned: boolean
    sendAt: string
    sla: boolean
    teamUnassigned: boolean
  }
  "com.example.backend.integration.digest.web.DigestController.SettingResponse": {
    assigned: boolean
    sendAt: string
    sla: boolean
    teamUnassigned: boolean
  }
  "com.example.backend.integration.intake.web.MailOutcomeResponse": {
    outcome: "CREATED" | "COMMENTED" | "DUPLICATE" | "AUTOMATED" | "NO_SERVICE" | "UNKNOWN_SENDER" | "NOT_ADMITTED" | "EMPTY_REPLY" | "NO_APPROVER"
    request?: string | null
  }
  "com.example.backend.integration.intake.web.WebhookIntakeController.CreatedResponse": {
    request: string
  }
  "com.example.backend.integration.intake.web.WebhookIntakeController.SubmissionBody": {
    details?: string | null
    summary: string
  }
  "com.example.backend.integration.notification.web.CustomerNoticeBody": {
    body: string
    enabled: boolean
    subject: string
  }
  "com.example.backend.integration.notification.web.CustomerNoticeResponse": {
    body: string
    customized: boolean
    enabled: boolean
    event: "SUBMITTED" | "REPLIED" | "STATUS_CHANGED"
    placeholders: (string)[]
    subject: string
  }
  "com.example.backend.itsm.affectedservice.web.AffectedServiceController.AffectedRequest": {
    assignee?: string | null
    key: string
    priority: "HIGHEST" | "HIGH" | "MEDIUM" | "LOW" | "LOWEST"
    status: Schemas["com.example.backend.itsm.affectedservice.web.AffectedServiceController.Status"]
    summary: string
    updatedAt: string
    workCategory: "SERVICE_REQUEST" | "INCIDENT" | "PROBLEM" | "CHANGE"
  }
  "com.example.backend.itsm.affectedservice.web.AffectedServiceController.LinkedService": {
    id: string
    name: string
    owners: (string)[]
  }
  "com.example.backend.itsm.affectedservice.web.AffectedServiceController.LinksBody": {
    serviceIds: (string)[]
  }
  "com.example.backend.itsm.affectedservice.web.AffectedServiceController.Status": {
    category: "WAITING_FOR_SUPPORT" | "IN_PROGRESS" | "WAITING_FOR_CUSTOMER" | "WAITING_FOR_VENDOR" | "RESOLVED" | "CLOSED"
    name: string
  }
  "com.example.backend.itsm.change.web.ChangeFreezeController.FreezeBody": {
    end: string
    name: string
    start: string
  }
  "com.example.backend.itsm.change.web.ChangeFreezeController.FreezeResponse": {
    end: string
    id: string
    name: string
    start: string
  }
  "com.example.backend.itsm.change.web.ChangeRecordController.ChangeRecordBody": {
    rollbackPlan: string
    type: "STANDARD" | "NORMAL" | "EMERGENCY"
  }
  "com.example.backend.itsm.change.web.ChangeRecordController.ChangeRecordResponse": {
    review?: Schemas["com.example.backend.itsm.change.web.ChangeRecordController.ChangeReviewBody"] | null
    rollbackPlan: string
    type: "STANDARD" | "NORMAL" | "EMERGENCY"
  }
  "com.example.backend.itsm.change.web.ChangeRecordController.ChangeReviewBody": {
    notes: string
    result: "SUCCESS" | "PARTIAL" | "FAILED"
  }
  "com.example.backend.itsm.maintenancewindow.web.MaintenanceWindowController.AffectedCompanyResponse": {
    fits?: boolean | null
    id: string
    name: string
    windows: (Schemas["com.example.backend.itsm.maintenancewindow.web.MaintenanceWindowController.WindowBody"])[]
  }
  "com.example.backend.itsm.maintenancewindow.web.MaintenanceWindowController.WindowBody": {
    day: "MONDAY" | "TUESDAY" | "WEDNESDAY" | "THURSDAY" | "FRIDAY" | "SATURDAY" | "SUNDAY"
    end: string
    start: string
  }
  "com.example.backend.itsm.maintenancewindow.web.MaintenanceWindowController.WindowsBody": {
    windows: (Schemas["com.example.backend.itsm.maintenancewindow.web.MaintenanceWindowController.WindowBody"])[]
  }
  "com.example.backend.itsm.majorincident.web.MajorIncidentController.DeclaredResponse": {
    assignee?: string | null
    declaredAt: string
    declaredBy: string
    key: string
    review?: Schemas["com.example.backend.itsm.majorincident.web.MajorIncidentController.ReviewResponse"] | null
    status: Schemas["com.example.backend.itsm.majorincident.web.MajorIncidentController.Status"]
    summary: string
  }
  "com.example.backend.itsm.majorincident.web.MajorIncidentController.IncidentResponse": {
    declaredAt: string
    declaredBy: string
    review?: Schemas["com.example.backend.itsm.majorincident.web.MajorIncidentController.ReviewResponse"] | null
  }
  "com.example.backend.itsm.majorincident.web.MajorIncidentController.OfRequest": {
    incident?: Schemas["com.example.backend.itsm.majorincident.web.MajorIncidentController.IncidentResponse"] | null
  }
  "com.example.backend.itsm.majorincident.web.MajorIncidentController.ReviewBody": {
    actions: string
    cause: string
  }
  "com.example.backend.itsm.majorincident.web.MajorIncidentController.ReviewResponse": {
    actions: string
    cause: string
    reviewedAt: string
    reviewedBy: string
  }
  "com.example.backend.itsm.majorincident.web.MajorIncidentController.Status": {
    category: "WAITING_FOR_SUPPORT" | "IN_PROGRESS" | "WAITING_FOR_CUSTOMER" | "WAITING_FOR_VENDOR" | "RESOLVED" | "CLOSED"
    name: string
  }
  "com.example.backend.itsm.problem.web.ProblemRecordController.KnownErrorResponse": {
    fixChange?: Schemas["com.example.backend.itsm.problem.web.ProblemRecordController.RequestSummary"] | null
    key: string
    rootCause: string
    status: Schemas["com.example.backend.itsm.problem.web.ProblemRecordController.Status"]
    summary: string
    workaround: string
  }
  "com.example.backend.itsm.problem.web.ProblemRecordController.ProblemRecordBody": {
    knownError: boolean
    rootCause: string
    workaround: string
  }
  "com.example.backend.itsm.problem.web.ProblemRecordController.RequestSummary": {
    key: string
    status: Schemas["com.example.backend.itsm.problem.web.ProblemRecordController.Status"]
    summary: string
  }
  "com.example.backend.itsm.problem.web.ProblemRecordController.Status": {
    category: "WAITING_FOR_SUPPORT" | "IN_PROGRESS" | "WAITING_FOR_CUSTOMER" | "WAITING_FOR_VENDOR" | "RESOLVED" | "CLOSED"
    name: string
  }
  "com.example.backend.itsm.requestannouncement.web.RequestAnnouncementController.AnnouncementBody": {
    body: string
    customers?: (Schemas["com.example.backend.itsm.requestannouncement.web.RequestAnnouncementController.Customer"])[] | null
    endsAt?: string | null
    itServiceKey: string
    startsAt: string
    title: string
    tone: "INFO" | "MAINTENANCE" | "OUTAGE"
  }
  "com.example.backend.itsm.requestannouncement.web.RequestAnnouncementController.AnnouncementResponse": {
    endsAt?: string | null
    id: string
    notifiedAt?: string | null
    startsAt: string
    title: string
    tone: "INFO" | "MAINTENANCE" | "OUTAGE"
  }
  "com.example.backend.itsm.requestannouncement.web.RequestAnnouncementController.Customer": {
    id: string
    kind: "ORGANIZATION" | "COMPANY"
  }
  "com.example.backend.platform.branding.web.BrandingController.BrandingResponse": {
    color: "INDIGO" | "BLUE" | "TEAL" | "GREEN" | "VIOLET" | "ROSE" | "SLATE"
    logoUpdatedAt?: string | null
    name: string
  }
  "com.example.backend.platform.branding.web.BrandingController.ColorBody": {
    color: "INDIGO" | "BLUE" | "TEAL" | "GREEN" | "VIOLET" | "ROSE" | "SLATE"
  }
  "com.example.backend.platform.branding.web.BrandingController.NameBody": {
    name: string
  }
  "com.example.backend.platform.department.web.CalendarRequest": {
    holidays: (Schemas["com.example.backend.platform.department.web.CalendarRequest.HolidayItem"])[]
    timeZone: string
    workingHours: (Schemas["com.example.backend.platform.department.web.CalendarRequest.Day"])[]
  }
  "com.example.backend.platform.department.web.CalendarRequest.Day": {
    day: "MONDAY" | "TUESDAY" | "WEDNESDAY" | "THURSDAY" | "FRIDAY" | "SATURDAY" | "SUNDAY"
    end: string
    start: string
  }
  "com.example.backend.platform.department.web.CalendarRequest.HolidayItem": {
    date: string
    name: string
  }
  "com.example.backend.platform.department.web.CalendarResponse": {
    holidays: (Schemas["com.example.backend.platform.department.web.CalendarResponse.HolidayItem"])[]
    timeZone: string
    workingHours: (Schemas["com.example.backend.platform.department.web.CalendarResponse.Day"])[]
  }
  "com.example.backend.platform.department.web.CalendarResponse.Day": {
    day: "MONDAY" | "TUESDAY" | "WEDNESDAY" | "THURSDAY" | "FRIDAY" | "SATURDAY" | "SUNDAY"
    end: string
    start: string
  }
  "com.example.backend.platform.department.web.CalendarResponse.HolidayItem": {
    date: string
    name: string
  }
  "com.example.backend.platform.department.web.DepartmentController.DepartmentBody": {
    members: (Schemas["com.example.backend.platform.department.web.DepartmentController.MemberBody"])[]
    name: string
    portalUrl?: string | null
  }
  "com.example.backend.platform.department.web.DepartmentController.DepartmentResponse": {
    administersSystem: boolean
    id: string
    members: (Schemas["com.example.backend.platform.department.web.DepartmentController.MemberResponse"])[]
    name: string
    portalUrl?: string | null
  }
  "com.example.backend.platform.department.web.DepartmentController.MemberBody": {
    role: "LEAD" | "REGULAR" | "CONTRACT"
    userId: string
  }
  "com.example.backend.platform.department.web.DepartmentController.MemberResponse": {
    displayName: string
    id: string
    role: "LEAD" | "REGULAR" | "CONTRACT"
  }
  "com.example.backend.platform.department.web.DepartmentDocumentController.DocumentResponse": {
    contentType: string
    fileName: string
    id: string
    readable: boolean
    size: number
    title: string
    uploadedAt: string
    uploadedBy?: string | null
  }
  "com.example.backend.platform.identity.web.AccountController.NameBody": {
    displayName: string
  }
  "com.example.backend.platform.identity.web.AccountController.PasswordChangeBody": {
    currentPassword: string
    password: string
    revokeApiTokens?: boolean | null
  }
  "com.example.backend.platform.identity.web.AccountResponse": {
    displayName: string
    email: string
    id: string
    role: "CUSTOMER" | "AGENT" | "ADMIN"
    status: "INVITED" | "ACTIVE" | "DEACTIVATED"
  }
  "com.example.backend.platform.identity.web.ApiTokenController.IssuedResponse": {
    secret: string
    token: Schemas["com.example.backend.platform.identity.web.ApiTokenController.TokenResponse"]
  }
  "com.example.backend.platform.identity.web.ApiTokenController.NewTokenBody": {
    lifetimeDays?: number | null
    name: string
  }
  "com.example.backend.platform.identity.web.ApiTokenController.TokenResponse": {
    createdAt: string
    expiresAt: string
    id: string
    lastUsedAt?: string | null
    name: string
    scope: "EVERY_API" | "MCP_TOOLS"
  }
  "com.example.backend.platform.identity.web.InvitationBody": {
    displayName: string
    email: string
    role: "CUSTOMER" | "AGENT" | "ADMIN"
  }
  "com.example.backend.platform.identity.web.InvitationResponse": {
    link: string
    user: Schemas["com.example.backend.platform.identity.web.AccountResponse"]
  }
  "com.example.backend.platform.identity.web.OAuthAuthorizationController.ClientResponse": {
    name: string
    redirectsTo: string
  }
  "com.example.backend.platform.identity.web.OAuthAuthorizationController.DecisionBody": {
    approved: boolean
  }
  "com.example.backend.platform.identity.web.OAuthAuthorizationController.DecisionResponse": {
    redirectUri: string
  }
  "com.example.backend.platform.identity.web.OAuthClientController.RegisteredClient": {
    client_id?: string
    client_name?: string
    client_secret?: string
    grant_types?: (string)[]
    redirect_uris?: (string)[]
    response_types?: (string)[]
    token_endpoint_auth_method?: string
  }
  "com.example.backend.platform.identity.web.OAuthClientController.RegistrationBody": {
    client_name?: string
    redirect_uris: (string)[]
    token_endpoint_auth_method?: string
  }
  "com.example.backend.platform.identity.web.OAuthClientController.RegistrationError": {
    error: string
    error_description?: string
  }
  "com.example.backend.platform.identity.web.OAuthDiscoveryController.ResourceMetadata": {
    authorization_servers?: (string)[]
    bearer_methods_supported?: (string)[]
    resource: string
  }
  "com.example.backend.platform.identity.web.OAuthDiscoveryController.ServerMetadata": {
    authorization_endpoint?: string
    code_challenge_methods_supported?: (string)[]
    grant_types_supported?: (string)[]
    issuer: string
    registration_endpoint?: string
    response_types_supported?: (string)[]
    token_endpoint?: string
    token_endpoint_auth_methods_supported?: (string)[]
  }
  "com.example.backend.platform.identity.web.PasswordBody": {
    password: string
  }
  "com.example.backend.platform.identity.web.PasswordResetController.ResetBody": {
    email: string
  }
  "com.example.backend.platform.identity.web.PasswordSetupController.SetupResponse": {
    displayName: string
    email: string
  }
  "com.example.backend.platform.identity.web.SignUpController.SignUpBody": {
    displayName: string
    email: string
  }
  "com.example.backend.platform.identity.web.SignUpController.SignUpPolicy": {
    open: boolean
  }
  "com.example.backend.platform.identity.web.UserResponse": {
    displayName: string
    email: string
    id: string
    role: "CUSTOMER" | "AGENT" | "ADMIN"
  }
  "com.example.backend.platform.identity.web.UserUpdateBody": {
    active: boolean
    displayName: string
    role: "CUSTOMER" | "AGENT" | "ADMIN"
  }
  "com.example.backend.platform.itservice.web.EmailChannelBody": {
    address: string
    requestTypeId: string
  }
  "com.example.backend.platform.itservice.web.EmailChannelResponse": {
    channel?: Schemas["com.example.backend.platform.itservice.web.EmailChannelBody"] | null
  }
  "com.example.backend.platform.itservice.web.ItServiceDetailsRequest": {
    departmentId: string
    description: string
    name: string
    repliesNeedApproval: boolean
  }
  "com.example.backend.platform.itservice.web.ItServiceRequest": {
    departmentId: string
    description: string
    key: string
    name: string
  }
  "com.example.backend.platform.itservice.web.ItServiceResponse": {
    departmentId?: string | null
    departmentPortalUrl?: string | null
    description: string
    id: string
    key: string
    manageable: boolean
    name: string
    portal: Schemas["com.example.backend.platform.itservice.web.ItServiceResponse.Portal"]
    repliesNeedApproval: boolean
  }
  "com.example.backend.platform.itservice.web.ItServiceResponse.Portal": {
    color: "BLUE" | "TEAL" | "GREEN" | "VIOLET" | "ROSE" | "AMBER"
    greeting: string
    icon: "HEADSET" | "NETWORK" | "CLOUD" | "SHIELD" | "SERVER" | "MONITOR" | "KEY" | "MAIL" | "DATABASE" | "PHONE"
  }
  "com.example.backend.platform.itservice.web.OrganizationReachController.OrganizationRef": {
    id: string
    name: string
  }
  "com.example.backend.platform.itservice.web.PortalRequest": {
    color: "BLUE" | "TEAL" | "GREEN" | "VIOLET" | "ROSE" | "AMBER"
    greeting: string
    icon: "HEADSET" | "NETWORK" | "CLOUD" | "SHIELD" | "SERVER" | "MONITOR" | "KEY" | "MAIL" | "DATABASE" | "PHONE"
  }
  "com.example.backend.platform.itservice.web.RequestTypeRequest": {
    description: string
    fields: (Schemas["com.example.backend.platform.itservice.web.RequestTypeRequest.Field"])[]
    group?: string | null
    name: string
    standardChange?: boolean | null
    workCategory: "SERVICE_REQUEST" | "INCIDENT" | "PROBLEM" | "CHANGE"
  }
  "com.example.backend.platform.itservice.web.RequestTypeRequest.Condition": {
    field: number
    option: string
  }
  "com.example.backend.platform.itservice.web.RequestTypeRequest.Field": {
    id?: string | null
    kind: "SHORT_TEXT" | "LONG_TEXT" | "SELECT" | "MULTI_SELECT" | "DATE" | "NUMBER" | "CHECKBOX" | "USER"
    label: string
    options: (string)[]
    required: boolean
    shownWhen?: Schemas["com.example.backend.platform.itservice.web.RequestTypeRequest.Condition"] | null
  }
  "com.example.backend.platform.itservice.web.RequestTypeResponse": {
    description: string
    fields: (Schemas["com.example.backend.platform.itservice.web.RequestTypeResponse.Field"])[]
    group: string
    id: string
    name: string
    standardChange: boolean
    workCategory: "SERVICE_REQUEST" | "INCIDENT" | "PROBLEM" | "CHANGE"
  }
  "com.example.backend.platform.itservice.web.RequestTypeResponse.Condition": {
    field: number
    option: string
  }
  "com.example.backend.platform.itservice.web.RequestTypeResponse.Field": {
    id: string
    kind: "SHORT_TEXT" | "LONG_TEXT" | "SELECT" | "MULTI_SELECT" | "DATE" | "NUMBER" | "CHECKBOX" | "USER"
    label: string
    options: (string)[]
    required: boolean
    shownWhen?: Schemas["com.example.backend.platform.itservice.web.RequestTypeResponse.Condition"] | null
  }
  "com.example.backend.platform.itservice.web.WebhookController.CreatedResponse": {
    url: string
    webhook: Schemas["com.example.backend.platform.itservice.web.WebhookController.WebhookResponse"]
  }
  "com.example.backend.platform.itservice.web.WebhookController.WebhookBody": {
    name: string
    requestTypeId: string
  }
  "com.example.backend.platform.itservice.web.WebhookController.WebhookResponse": {
    createdAt: string
    id: string
    lastReceivedAt?: string | null
    name: string
    requestTypeId: string
  }
  "com.example.backend.platform.organization.domain.CustomerScope": {
    id: string
    kind: "ORGANIZATION" | "COMPANY"
    name: string
  }
  "com.example.backend.platform.organization.web.CustomerCompanyController.MyCompanyResponse": {
    id: string
    name: string
  }
  "com.example.backend.platform.organization.web.CustomerCompanyRequest": {
    name: string
  }
  "com.example.backend.platform.organization.web.CustomerCompanyResponse": {
    id: string
    name: string
    organizations: (Schemas["com.example.backend.platform.organization.web.OrganizationResponse"])[]
  }
  "com.example.backend.platform.organization.web.CustomerImportController.ImportBody": {
    rows: (Schemas["com.example.backend.platform.organization.web.CustomerImportController.Row"])[]
  }
  "com.example.backend.platform.organization.web.CustomerImportController.ImportResponse": {
    companies: number
    imported: boolean
    invitations: number
    memberships: number
    organizations: number
    problems: (Schemas["com.example.backend.platform.organization.web.CustomerImportController.ProblemResponse"])[]
    rows: number
  }
  "com.example.backend.platform.organization.web.CustomerImportController.ProblemResponse": {
    problem: "COMPANY_MISSING" | "COMPANY_TOO_LONG" | "ORGANIZATION_TOO_LONG" | "ORGANIZATION_IN_OTHER_COMPANY" | "ORGANIZATION_MISSING" | "INVALID_EMAIL" | "NOT_A_CUSTOMER" | "NAME_MISSING" | "NAME_TOO_LONG"
    row: number
  }
  "com.example.backend.platform.organization.web.CustomerImportController.Row": {
    company: string
    email: string
    name: string
    organization: string
  }
  "com.example.backend.platform.organization.web.CustomerInvitationController.InvitableResponse": {
    companyName?: string | null
    id: string
    name: string
  }
  "com.example.backend.platform.organization.web.CustomerInvitationController.InvitationBody": {
    displayName: string
    email: string
  }
  "com.example.backend.platform.organization.web.CustomerInvitationController.InvitedResponse": {
    invited: boolean
  }
  "com.example.backend.platform.organization.web.MemberRequest": {
    email: string
  }
  "com.example.backend.platform.organization.web.MemberResponse": {
    displayName: string
    email: string
    id: string
  }
  "com.example.backend.platform.organization.web.MoveRequest": {
    companyId: string
  }
  "com.example.backend.platform.organization.web.NewOrganizationRequest": {
    companyId?: string | null
    name: string
  }
  "com.example.backend.platform.organization.web.OrganizationRequest": {
    name: string
  }
  "com.example.backend.platform.organization.web.OrganizationResponse": {
    id: string
    name: string
  }
  "com.example.backend.platform.team.web.TeamController.Person": {
    displayName: string
    id: string
  }
  "com.example.backend.platform.team.web.TeamController.TeamBody": {
    assignment: "MANUAL" | "ROUND_ROBIN" | "FEWEST_OPEN"
    digestAddress?: string | null
    memberIds: (string)[]
    name: string
  }
  "com.example.backend.platform.team.web.TeamController.TeamResponse": {
    assignment: "MANUAL" | "ROUND_ROBIN" | "FEWEST_OPEN"
    digestAddress?: string | null
    id: string
    members: (Schemas["com.example.backend.platform.team.web.TeamController.Person"])[]
    name: string
  }
  "com.example.backend.platform.workflow.web.WorkflowBody": {
    initial: number
    statuses: (Schemas["com.example.backend.platform.workflow.web.WorkflowBody.Status"])[]
    transitions: (Schemas["com.example.backend.platform.workflow.web.WorkflowBody.Transition"])[]
  }
  "com.example.backend.platform.workflow.web.WorkflowBody.Approval": {
    approved: number
    approvers: (Schemas["com.example.backend.platform.workflow.web.WorkflowBody.Approver"])[]
    declined: number
    needed: number
    scope: "EVERY_REQUEST" | "HIGH_RISK_CHANGES"
  }
  "com.example.backend.platform.workflow.web.WorkflowBody.Approver": {
    displayName?: string | null
    email: string
  }
  "com.example.backend.platform.workflow.web.WorkflowBody.Status": {
    approval?: Schemas["com.example.backend.platform.workflow.web.WorkflowBody.Approval"] | null
    category: "WAITING_FOR_SUPPORT" | "IN_PROGRESS" | "WAITING_FOR_CUSTOMER" | "WAITING_FOR_VENDOR" | "RESOLVED" | "CLOSED"
    id?: string | null
    name: string
  }
  "com.example.backend.platform.workflow.web.WorkflowBody.Transition": {
    from: number
    to: number
  }
  "com.example.backend.selfservice.announcement.web.AnnouncementController.AnnouncementBody": {
    body: string
    customers?: (Schemas["com.example.backend.selfservice.announcement.web.AnnouncementController.Customer"])[] | null
    endsAt?: string | null
    itServiceKey?: string | null
    startsAt: string
    title: string
    tone: "INFO" | "MAINTENANCE" | "OUTAGE"
  }
  "com.example.backend.selfservice.announcement.web.AnnouncementController.AnnouncementResponse": {
    body: string
    endsAt?: string | null
    id: string
    itServiceKey?: string | null
    startsAt: string
    title: string
    tone: "INFO" | "MAINTENANCE" | "OUTAGE"
  }
  "com.example.backend.selfservice.announcement.web.AnnouncementController.Customer": {
    id: string
    kind: "ORGANIZATION" | "COMPANY"
  }
  "com.example.backend.selfservice.announcement.web.AnnouncementController.MailResponse": {
    recipients: number
  }
  "com.example.backend.selfservice.announcement.web.AnnouncementController.ManagedAnnouncementResponse": {
    body: string
    customers: (Schemas["com.example.backend.selfservice.announcement.web.AnnouncementController.Customer"])[]
    endsAt?: string | null
    id: string
    itServiceKey?: string | null
    notifiedAt?: string | null
    startsAt: string
    title: string
    tone: "INFO" | "MAINTENANCE" | "OUTAGE"
  }
  "com.example.backend.selfservice.announcement.web.AnnouncementController.ServiceStatusResponse": {
    condition: "OPERATIONAL" | "MAINTENANCE" | "OUTAGE"
    current: (Schemas["com.example.backend.selfservice.announcement.web.AnnouncementController.AnnouncementResponse"])[]
    itServiceKey: string
    itServiceName: string
    upcoming: (Schemas["com.example.backend.selfservice.announcement.web.AnnouncementController.AnnouncementResponse"])[]
  }
  "com.example.backend.selfservice.announcement.web.AnnouncementController.StatusPageResponse": {
    general: (Schemas["com.example.backend.selfservice.announcement.web.AnnouncementController.AnnouncementResponse"])[]
    services: (Schemas["com.example.backend.selfservice.announcement.web.AnnouncementController.ServiceStatusResponse"])[]
  }
  "com.example.backend.selfservice.helpcenter.web.HelpCenterController.ArticleResponse": {
    body: string
    id: string
    itService: Schemas["com.example.backend.selfservice.helpcenter.web.HelpCenterController.ItServiceSummary"]
    title: string
  }
  "com.example.backend.selfservice.helpcenter.web.HelpCenterController.ItServiceSummary": {
    key: string
    name: string
  }
  "com.example.backend.selfservice.helpcenter.web.HelpCenterController.RequestTypeResponse": {
    description: string
    group: string
    id: string
    itService: Schemas["com.example.backend.selfservice.helpcenter.web.HelpCenterController.ItServiceSummary"]
    name: string
  }
  "com.example.backend.selfservice.helpcenter.web.HelpCenterController.SearchResponse": {
    articles: (Schemas["com.example.backend.selfservice.helpcenter.web.HelpCenterController.ArticleResponse"])[]
    requestTypes: (Schemas["com.example.backend.selfservice.helpcenter.web.HelpCenterController.RequestTypeResponse"])[]
  }
  "com.example.backend.selfservice.knowledge.web.ArticleCustomer": {
    id: string
    kind: "ORGANIZATION" | "COMPANY"
  }
  "com.example.backend.selfservice.knowledge.web.ArticleRequest": {
    audience: "PUBLIC" | "CONTRACTED" | "CUSTOMERS" | "STAFF"
    body: string
    customers: (Schemas["com.example.backend.selfservice.knowledge.web.ArticleCustomer"])[]
    published: boolean
    title: string
  }
  "com.example.backend.selfservice.knowledge.web.ArticleResponse": {
    audience: "PUBLIC" | "CONTRACTED" | "CUSTOMERS" | "STAFF"
    body: string
    customers: (Schemas["com.example.backend.selfservice.knowledge.web.ArticleCustomer"])[]
    helpful: number
    id: string
    published: boolean
    thumbnailUpdatedAt?: string | null
    title: string
    unhelpful: number
    updatedAt: string
  }
  "com.example.backend.selfservice.knowledge.web.FeedbackRequest": {
    helpful: boolean
  }
  "com.example.backend.servicedesk.approver.web.ApproverController.ApprovalResponse": {
    approvedBy: (Schemas["com.example.backend.servicedesk.approver.web.ApproverController.ApproverResponse"])[]
    approvers: (Schemas["com.example.backend.servicedesk.approver.web.ApproverController.ApproverResponse"])[]
    needed: number
  }
  "com.example.backend.servicedesk.approver.web.ApproverController.ApproverBody": {
    email: string
  }
  "com.example.backend.servicedesk.approver.web.ApproverController.ApproverResponse": {
    displayName: string
    id: string
  }
  "com.example.backend.servicedesk.bulk.web.BulkController.Outcome": {
    skipped: (string)[]
    updated: (string)[]
  }
  "com.example.backend.servicedesk.bulk.web.BulkRequest": {
    change: Schemas["com.example.backend.servicedesk.bulk.web.BulkRequest.AddLabel"] | Schemas["com.example.backend.servicedesk.bulk.web.BulkRequest.Assign"] | Schemas["com.example.backend.servicedesk.bulk.web.BulkRequest.Move"] | Schemas["com.example.backend.servicedesk.bulk.web.BulkRequest.Prioritize"]
    keys: (string)[]
  }
  "com.example.backend.servicedesk.bulk.web.BulkRequest.AddLabel": Schemas["com.example.backend.servicedesk.bulk.web.BulkRequest.Change"] & {
    label: string
    type: "LABEL"
  }
  "com.example.backend.servicedesk.bulk.web.BulkRequest.Assign": Schemas["com.example.backend.servicedesk.bulk.web.BulkRequest.Change"] & {
    assigneeId?: string | null
    type: "ASSIGN"
  }
  "com.example.backend.servicedesk.bulk.web.BulkRequest.Change": {
    type: string
  }
  "com.example.backend.servicedesk.bulk.web.BulkRequest.Move": Schemas["com.example.backend.servicedesk.bulk.web.BulkRequest.Change"] & {
    status: string
    type: "STATUS"
  }
  "com.example.backend.servicedesk.bulk.web.BulkRequest.Prioritize": Schemas["com.example.backend.servicedesk.bulk.web.BulkRequest.Change"] & {
    priority: "HIGHEST" | "HIGH" | "MEDIUM" | "LOW" | "LOWEST"
    type: "PRIORITY"
  }
  "com.example.backend.servicedesk.commentedit.web.CommentEditController.EditBody": {
    body: string
  }
  "com.example.backend.servicedesk.delegation.web.ApprovalDelegationController.DelegateBody": {
    email: string
  }
  "com.example.backend.servicedesk.delegation.web.ApprovalDelegationController.DelegateResponse": {
    displayName: string
    id: string
  }
  "com.example.backend.servicedesk.delegation.web.ApprovalDelegationController.DelegationResponse": {
    delegate?: Schemas["com.example.backend.servicedesk.delegation.web.ApprovalDelegationController.DelegateResponse"] | null
  }
  "com.example.backend.servicedesk.intakeservice.web.IntakeServiceController.ContractResponse": {
    applied: boolean
    endsOn?: string | null
    options: (string)[]
    party: Schemas["com.example.backend.servicedesk.intakeservice.web.IntakeServiceController.PartyRef"]
    plan: string
    startsOn: string
  }
  "com.example.backend.servicedesk.intakeservice.web.IntakeServiceController.IntakeResponse": {
    appliedPlan?: string | null
    contracts: (Schemas["com.example.backend.servicedesk.intakeservice.web.IntakeServiceController.ContractResponse"])[]
    service: Schemas["com.example.backend.servicedesk.intakeservice.web.IntakeServiceController.ServiceRef"]
  }
  "com.example.backend.servicedesk.intakeservice.web.IntakeServiceController.PartyRef": {
    kind: "ORGANIZATION" | "COMPANY"
    name: string
  }
  "com.example.backend.servicedesk.intakeservice.web.IntakeServiceController.ServiceRef": {
    id: string
    name: string
  }
  "com.example.backend.servicedesk.link.web.LinkRequest": {
    closeAsDuplicate: boolean
    kind: "RELATES" | "DUPLICATES" | "BLOCKS" | "CAUSED_BY" | "FIXED_BY"
    target: string
  }
  "com.example.backend.servicedesk.link.web.RequestLinkResponse": {
    direction: "OUTWARD" | "INWARD"
    id: string
    key: string
    kind: "RELATES" | "DUPLICATES" | "BLOCKS" | "CAUSED_BY" | "FIXED_BY"
    status: Schemas["com.example.backend.servicedesk.link.web.RequestLinkResponse.Status"]
    summary: string
  }
  "com.example.backend.servicedesk.link.web.RequestLinkResponse.Status": {
    category: "WAITING_FOR_SUPPORT" | "IN_PROGRESS" | "WAITING_FOR_CUSTOMER" | "WAITING_FOR_VENDOR" | "RESOLVED" | "CLOSED"
    id: string
    name: string
  }
  "com.example.backend.servicedesk.onbehalf.web.BehalfRequestController.BehalfBody": {
    answers: Record<string, string>
    customerId: string
    details: string
    requestTypeId: string
    summary: string
  }
  "com.example.backend.servicedesk.onbehalf.web.BehalfRequestController.Created": {
    key: string
  }
  "com.example.backend.servicedesk.onbehalf.web.BehalfRequestController.CustomerResponse": {
    displayName: string
    email: string
    id: string
  }
  "com.example.backend.servicedesk.participant.web.RequestPeopleController.PersonBody": {
    email: string
  }
  "com.example.backend.servicedesk.participant.web.RequestPeopleController.PersonResponse": {
    account: boolean
    id?: string | null
    name: string
  }
  "com.example.backend.servicedesk.recurringwork.web.RecurringWorkController.RecurringWorkBody": {
    details: string
    enabled: boolean
    endsOn?: string | null
    frequency: "DAILY" | "WEEKLY" | "MONTHLY"
    holidayPolicy: "KEEP" | "SKIP" | "BEFORE" | "AFTER"
    intervalMonths: number
    monthDay?: number | null
    priority: "HIGHEST" | "HIGH" | "MEDIUM" | "LOW" | "LOWEST"
    reporterId: string
    requestTypeId: string
    startsOn: string
    summary: string
    time: string
    weekday?: "MONDAY" | "TUESDAY" | "WEDNESDAY" | "THURSDAY" | "FRIDAY" | "SATURDAY" | "SUNDAY" | null
  }
  "com.example.backend.servicedesk.recurringwork.web.RecurringWorkController.RecurringWorkResponse": {
    details: string
    enabled: boolean
    endsOn?: string | null
    frequency: "DAILY" | "WEEKLY" | "MONTHLY"
    holidayPolicy: "KEEP" | "SKIP" | "BEFORE" | "AFTER"
    id: string
    intervalMonths: number
    monthDay?: number | null
    nextRunAt?: string | null
    priority: "HIGHEST" | "HIGH" | "MEDIUM" | "LOW" | "LOWEST"
    reporter: Schemas["com.example.backend.servicedesk.recurringwork.web.RecurringWorkController.ReporterResponse"]
    requestTypeId: string
    startsOn: string
    summary: string
    time: string
    weekday?: "MONDAY" | "TUESDAY" | "WEDNESDAY" | "THURSDAY" | "FRIDAY" | "SATURDAY" | "SUNDAY" | null
  }
  "com.example.backend.servicedesk.recurringwork.web.RecurringWorkController.ReporterResponse": {
    displayName: string
    id: string
  }
  "com.example.backend.servicedesk.replyapproval.web.HeldReplyResponse": {
    at: string
    author?: string | null
    body: string
    id: string
    requestKey: string
    summary: string
  }
  "com.example.backend.servicedesk.replyapproval.web.ReplyDecisionRequest": {
    decision: "APPROVED" | "DECLINED"
    reason?: string | null
  }
  "com.example.backend.servicedesk.replytemplate.web.ReplyTemplateController.TemplateBody": {
    body: string
    name: string
  }
  "com.example.backend.servicedesk.replytemplate.web.ReplyTemplateController.TemplateResponse": {
    body: string
    id: string
    name: string
  }
  "com.example.backend.servicedesk.request.web.ActivityResponse": {
    actor: Schemas["com.example.backend.servicedesk.request.web.ActivityResponse.MailCopy"] | Schemas["com.example.backend.servicedesk.request.web.ActivityResponse.Person"] | Schemas["com.example.backend.servicedesk.request.web.ActivityResponse.Rule"]
    at: string
    change: Schemas["com.example.backend.servicedesk.request.web.ActivityResponse.ApprovalDecided"] | Schemas["com.example.backend.servicedesk.request.web.ActivityResponse.AssigneeChanged"] | Schemas["com.example.backend.servicedesk.request.web.ActivityResponse.ChangePlanned"] | Schemas["com.example.backend.servicedesk.request.web.ActivityResponse.Commented"] | Schemas["com.example.backend.servicedesk.request.web.ActivityResponse.LabelsChanged"] | Schemas["com.example.backend.servicedesk.request.web.ActivityResponse.Moved"] | Schemas["com.example.backend.servicedesk.request.web.ActivityResponse.PriorityChanged"] | Schemas["com.example.backend.servicedesk.request.web.ActivityResponse.StatusChanged"] | Schemas["com.example.backend.servicedesk.request.web.ActivityResponse.TeamChanged"]
  }
  "com.example.backend.servicedesk.request.web.ActivityResponse.ActorResponse": {
    type: string
  }
  "com.example.backend.servicedesk.request.web.ActivityResponse.ApprovalDecided": Schemas["com.example.backend.servicedesk.request.web.ActivityResponse.Change"] & {
    decision: "APPROVED" | "DECLINED"
    onBehalfOf?: Schemas["com.example.backend.servicedesk.request.web.ParticipantResponse"] | null
    type: "APPROVAL_DECIDED"
  }
  "com.example.backend.servicedesk.request.web.ActivityResponse.AssigneeChanged": Schemas["com.example.backend.servicedesk.request.web.ActivityResponse.Change"] & {
    from?: Schemas["com.example.backend.servicedesk.request.web.ParticipantResponse"] | null
    to?: Schemas["com.example.backend.servicedesk.request.web.ParticipantResponse"] | null
    type: "ASSIGNEE_CHANGED"
  }
  "com.example.backend.servicedesk.request.web.ActivityResponse.Change": {
    type: string
  }
  "com.example.backend.servicedesk.request.web.ActivityResponse.ChangePlanned": Schemas["com.example.backend.servicedesk.request.web.ActivityResponse.Change"] & {
    risk: "LOW" | "MEDIUM" | "HIGH"
    type: "CHANGE_PLANNED"
  }
  "com.example.backend.servicedesk.request.web.ActivityResponse.Commented": Schemas["com.example.backend.servicedesk.request.web.ActivityResponse.Change"] & {
    attachments: (Schemas["com.example.backend.servicedesk.request.web.AttachmentResponse"])[]
    body: string
    deleted: boolean
    editedAt?: string | null
    id: string
    internal: boolean
    mentioned: (Schemas["com.example.backend.servicedesk.request.web.ParticipantResponse"])[]
    review?: Schemas["com.example.backend.servicedesk.request.web.ActivityResponse.Review"] | null
    type: "COMMENTED"
  }
  "com.example.backend.servicedesk.request.web.ActivityResponse.Label": {
    category: "WAITING_FOR_SUPPORT" | "IN_PROGRESS" | "WAITING_FOR_CUSTOMER" | "WAITING_FOR_VENDOR" | "RESOLVED" | "CLOSED"
    name: string
  }
  "com.example.backend.servicedesk.request.web.ActivityResponse.LabelsChanged": Schemas["com.example.backend.servicedesk.request.web.ActivityResponse.Change"] & {
    from: (string)[]
    to: (string)[]
    type: "LABELS_CHANGED"
  }
  "com.example.backend.servicedesk.request.web.ActivityResponse.MailCopy": Schemas["com.example.backend.servicedesk.request.web.ActivityResponse.ActorResponse"] & {
    address: string
    type: "MAIL_COPY"
  }
  "com.example.backend.servicedesk.request.web.ActivityResponse.Moved": Schemas["com.example.backend.servicedesk.request.web.ActivityResponse.Change"] & {
    from: string
    fromItService: string
    to: string
    toItService: string
    type: "MOVED"
  }
  "com.example.backend.servicedesk.request.web.ActivityResponse.Person": Schemas["com.example.backend.servicedesk.request.web.ActivityResponse.ActorResponse"] & {
    displayName: string
    id: string
    type: "PERSON"
  }
  "com.example.backend.servicedesk.request.web.ActivityResponse.PriorityChanged": Schemas["com.example.backend.servicedesk.request.web.ActivityResponse.Change"] & {
    from: "HIGHEST" | "HIGH" | "MEDIUM" | "LOW" | "LOWEST"
    to: "HIGHEST" | "HIGH" | "MEDIUM" | "LOW" | "LOWEST"
    type: "PRIORITY_CHANGED"
  }
  "com.example.backend.servicedesk.request.web.ActivityResponse.Review": {
    declineReason?: string | null
    reviewer?: Schemas["com.example.backend.servicedesk.request.web.ParticipantResponse"] | null
    state: "PENDING" | "APPROVED" | "DECLINED"
  }
  "com.example.backend.servicedesk.request.web.ActivityResponse.Rule": Schemas["com.example.backend.servicedesk.request.web.ActivityResponse.ActorResponse"] & {
    name: string
    type: "RULE"
  }
  "com.example.backend.servicedesk.request.web.ActivityResponse.StatusChanged": Schemas["com.example.backend.servicedesk.request.web.ActivityResponse.Change"] & {
    from: Schemas["com.example.backend.servicedesk.request.web.ActivityResponse.Label"]
    to: Schemas["com.example.backend.servicedesk.request.web.ActivityResponse.Label"]
    type: "STATUS_CHANGED"
  }
  "com.example.backend.servicedesk.request.web.ActivityResponse.TeamChanged": Schemas["com.example.backend.servicedesk.request.web.ActivityResponse.Change"] & {
    from?: string | null
    to?: string | null
    type: "TEAM_CHANGED"
  }
  "com.example.backend.servicedesk.request.web.AssetLinksRequest": {
    assetIds: (string)[]
  }
  "com.example.backend.servicedesk.request.web.AssignRequest": {
    assigneeId?: string | null
    seen?: Schemas["com.example.backend.servicedesk.request.web.AssignRequest.SeenAssignee"] | null
  }
  "com.example.backend.servicedesk.request.web.AssignRequest.SeenAssignee": {
    assigneeId?: string | null
  }
  "com.example.backend.servicedesk.request.web.AttachmentResponse": {
    contentType: string
    fileName: string
    id: string
    image: boolean
    size: number
  }
  "com.example.backend.servicedesk.request.web.ChangePlanRequest": {
    end: string
    risk: "LOW" | "MEDIUM" | "HIGH"
    start: string
  }
  "com.example.backend.servicedesk.request.web.CommentRequest": {
    attachmentIds?: (string)[] | null
    body: string
    internal: boolean
    mentionIds?: (string)[] | null
  }
  "com.example.backend.servicedesk.request.web.DecisionRequest": {
    decision: "APPROVED" | "DECLINED"
  }
  "com.example.backend.servicedesk.request.web.LabelsRequest": {
    labels: (string)[]
    seen?: Schemas["com.example.backend.servicedesk.request.web.LabelsRequest.SeenLabels"] | null
  }
  "com.example.backend.servicedesk.request.web.LabelsRequest.SeenLabels": {
    labels: (string)[]
  }
  "com.example.backend.servicedesk.request.web.LinkedAssetResponse": {
    id: string
    name: string
    typeName: string
  }
  "com.example.backend.servicedesk.request.web.ParticipantResponse": {
    displayName: string
    id: string
  }
  "com.example.backend.servicedesk.request.web.PriorityRequest": {
    priority: "HIGHEST" | "HIGH" | "MEDIUM" | "LOW" | "LOWEST"
    seen?: Schemas["com.example.backend.servicedesk.request.web.PriorityRequest.SeenPriority"] | null
  }
  "com.example.backend.servicedesk.request.web.PriorityRequest.SeenPriority": {
    priority: "HIGHEST" | "HIGH" | "MEDIUM" | "LOW" | "LOWEST"
  }
  "com.example.backend.servicedesk.request.web.QueueController.TeamRequest": {
    seen?: Schemas["com.example.backend.servicedesk.request.web.QueueController.TeamRequest.SeenTeam"] | null
    teamId?: string | null
  }
  "com.example.backend.servicedesk.request.web.QueueController.TeamRequest.SeenTeam": {
    teamId?: string | null
  }
  "com.example.backend.servicedesk.request.web.ReplyRequest": {
    attachmentIds?: (string)[] | null
    body: string
  }
  "com.example.backend.servicedesk.request.web.RequestController.SharingBody": {
    sharedWith?: string | null
  }
  "com.example.backend.servicedesk.request.web.RequestResponse": {
    answers: (Schemas["com.example.backend.servicedesk.request.web.RequestResponse.Answer"])[]
    approval?: Schemas["com.example.backend.servicedesk.request.web.RequestResponse.Approval"] | null
    assignee?: Schemas["com.example.backend.servicedesk.request.web.ParticipantResponse"] | null
    changePlan?: Schemas["com.example.backend.servicedesk.request.web.RequestResponse.ChangePlanResponse"] | null
    createdAt: string
    details: string
    itServiceKey: string
    key: string
    labels: (string)[]
    nextStatuses: (Schemas["com.example.backend.servicedesk.request.web.StatusResponse"])[]
    origin?: Schemas["com.example.backend.servicedesk.request.web.RequestResponse.Origin"] | null
    participants: (Schemas["com.example.backend.servicedesk.request.web.ParticipantResponse"])[]
    priority: "HIGHEST" | "HIGH" | "MEDIUM" | "LOW" | "LOWEST"
    reporter: Schemas["com.example.backend.servicedesk.request.web.ParticipantResponse"]
    reporterActions: ("REPLY" | "RESOLVE" | "REOPEN")[]
    reporterOrganizations: (Schemas["com.example.backend.servicedesk.request.web.RequestResponse.OrganizationRef"])[]
    requestTypeName: string
    sharedWith?: Schemas["com.example.backend.platform.organization.domain.CustomerScope"] | null
    status: Schemas["com.example.backend.servicedesk.request.web.StatusResponse"]
    summary: string
    team?: Schemas["com.example.backend.servicedesk.request.web.RequestResponse.Team"] | null
    updatedAt: string
    workCategory: "SERVICE_REQUEST" | "INCIDENT" | "PROBLEM" | "CHANGE"
  }
  "com.example.backend.servicedesk.request.web.RequestResponse.Answer": {
    fieldId: string
    kind: "SHORT_TEXT" | "LONG_TEXT" | "SELECT" | "MULTI_SELECT" | "DATE" | "NUMBER" | "CHECKBOX" | "USER"
    label: string
    value: string
  }
  "com.example.backend.servicedesk.request.web.RequestResponse.Approval": {
    approvedBy: (Schemas["com.example.backend.servicedesk.request.web.ParticipantResponse"])[]
    approvers: (Schemas["com.example.backend.servicedesk.request.web.ParticipantResponse"])[]
    awaitsYou: boolean
    delegations: (Schemas["com.example.backend.servicedesk.request.web.RequestResponse.Delegation"])[]
    needed: number
  }
  "com.example.backend.servicedesk.request.web.RequestResponse.ChangePlanResponse": {
    end: string
    risk: "LOW" | "MEDIUM" | "HIGH"
    start: string
  }
  "com.example.backend.servicedesk.request.web.RequestResponse.Delegation": {
    approverId: string
    delegate: Schemas["com.example.backend.servicedesk.request.web.ParticipantResponse"]
  }
  "com.example.backend.servicedesk.request.web.RequestResponse.OrganizationRef": {
    id: string
    name: string
  }
  "com.example.backend.servicedesk.request.web.RequestResponse.Origin": {
    assignee?: string | null
    customer?: string | null
    key: string
    reporter?: string | null
  }
  "com.example.backend.servicedesk.request.web.RequestResponse.Team": {
    id: string
    name: string
  }
  "com.example.backend.servicedesk.request.web.ScheduledChangeResponse": {
    overlaps: (string)[]
    request: Schemas["com.example.backend.servicedesk.request.web.RequestResponse"]
  }
  "com.example.backend.servicedesk.request.web.SlaResponse": {
    clocks: (Schemas["com.example.backend.servicedesk.request.web.SlaResponse.Clock"])[]
    request: string
  }
  "com.example.backend.servicedesk.request.web.SlaResponse.Clock": {
    elapsedMinutes: number
    goalMinutes: number
    metric: string
    phase: "RUNNING" | "PAUSED" | "STOPPED"
  }
  "com.example.backend.servicedesk.request.web.StatusResponse": {
    category: "WAITING_FOR_SUPPORT" | "IN_PROGRESS" | "WAITING_FOR_CUSTOMER" | "WAITING_FOR_VENDOR" | "RESOLVED" | "CLOSED"
    id: string
    name: string
  }
  "com.example.backend.servicedesk.request.web.SubmitRequestRequest": {
    answers: Record<string, string>
    assetIds?: (string)[] | null
    attachmentIds?: (string)[] | null
    details: string
    requestTypeId: string
    sharedWith?: string | null
    summary: string
  }
  "com.example.backend.servicedesk.request.web.TransitionRequest": {
    statusId: string
  }
  "com.example.backend.servicedesk.requestarticle.web.ArticleCaptureController.ArticleResponse": {
    id: string
    published: boolean
    title: string
  }
  "com.example.backend.servicedesk.requestimport.web.PastRequestImportController.ImportBody": {
    rows: (Schemas["com.example.backend.servicedesk.requestimport.web.PastRequestImportController.Row"])[]
    zone: string
  }
  "com.example.backend.servicedesk.requestimport.web.PastRequestImportController.ImportResponse": {
    imported: boolean
    problems: (Schemas["com.example.backend.servicedesk.requestimport.web.PastRequestImportController.ProblemResponse"])[]
    rows: number
  }
  "com.example.backend.servicedesk.requestimport.web.PastRequestImportController.ProblemResponse": {
    problem: "ORIGINAL_KEY_MISSING" | "ORIGINAL_KEY_TOO_LONG" | "ORIGINAL_KEY_IMPORTED" | "ORIGINAL_KEY_REPEATED" | "SUMMARY_MISSING" | "SUMMARY_TOO_LONG" | "DETAILS_TOO_LONG" | "CREATED_AT_MISSING" | "CREATED_AT_INVALID" | "CREATED_AT_IN_FUTURE" | "CLOSED_AT_INVALID" | "CLOSED_AT_IN_FUTURE" | "CLOSED_BEFORE_CREATED" | "ORIGINAL_REPORTER_TOO_LONG" | "ORIGINAL_CUSTOMER_TOO_LONG" | "ORIGINAL_ASSIGNEE_TOO_LONG" | "LOG_TOO_LONG"
    row: number
  }
  "com.example.backend.servicedesk.requestimport.web.PastRequestImportController.Row": {
    closedAt: string
    createdAt: string
    details: string
    log: string
    originalAssignee: string
    originalCustomer: string
    originalKey: string
    originalReporter: string
    priority: "HIGHEST" | "HIGH" | "MEDIUM" | "LOW" | "LOWEST"
    requestTypeId?: string | null
    summary: string
  }
  "com.example.backend.servicedesk.requestmove.web.RequestMoveController.DestinationResponse": {
    key: string
    name: string
    requestTypes: (Schemas["com.example.backend.servicedesk.requestmove.web.RequestMoveController.RequestTypeOption"])[]
  }
  "com.example.backend.servicedesk.requestmove.web.RequestMoveController.KeyResponse": {
    key: string
  }
  "com.example.backend.servicedesk.requestmove.web.RequestMoveController.MoveBody": {
    itServiceKey: string
    requestTypeId: string
  }
  "com.example.backend.servicedesk.requestmove.web.RequestMoveController.RequestTypeOption": {
    id: string
    name: string
  }
  "com.example.backend.servicedesk.retention.domain.PurgeCounts": {
    attachments: number
    endedCompanies: number
    requests: number
    serviceFiles: number
  }
  "com.example.backend.servicedesk.retention.domain.RetentionPolicy": {
    attachmentYears: number
    endedCompanyDays: number
    requestYears: number
    serviceFileDays: number
  }
  "com.example.backend.servicedesk.retention.web.RetentionController.HeldCompany": {
    id: string
    name: string
  }
  "com.example.backend.servicedesk.retention.web.RetentionController.HeldRequest": {
    key: string
    summary: string
  }
  "com.example.backend.servicedesk.retention.web.RetentionController.HoldBody": {
    companyId?: string | null
    requestKey?: string | null
  }
  "com.example.backend.servicedesk.retention.web.RetentionController.HoldResponse": {
    company?: Schemas["com.example.backend.servicedesk.retention.web.RetentionController.HeldCompany"] | null
    id: string
    placedAt: string
    placedBy: string
    request?: Schemas["com.example.backend.servicedesk.retention.web.RetentionController.HeldRequest"] | null
  }
  "com.example.backend.servicedesk.retention.web.RetentionController.PolicyBody": {
    attachmentYears: number
    endedCompanyDays: number
    requestYears: number
    serviceFileDays: number
  }
  "com.example.backend.servicedesk.retention.web.RetentionController.RetentionResponse": {
    due: Schemas["com.example.backend.servicedesk.retention.domain.PurgeCounts"]
    policy?: Schemas["com.example.backend.servicedesk.retention.domain.RetentionPolicy"] | null
  }
  "com.example.backend.servicedesk.satisfaction.web.RateRequest": {
    comment: string
    rating: number
  }
  "com.example.backend.servicedesk.satisfaction.web.SatisfactionBody": {
    comment: string
    ratedAt: string
    rating: number
  }
  "com.example.backend.servicedesk.savedfilter.web.QueueFilterBody": {
    assignees: Schemas["com.example.backend.servicedesk.savedfilter.web.QueueFilterBody.Assignees"]
    createdWithinDays?: number | null
    itServices: (string)[]
    labels: (string)[]
    notUpdatedForDays?: number | null
    order: "RECENTLY_UPDATED" | "LEAST_RECENTLY_UPDATED" | "NEWEST" | "OLDEST" | "PRIORITY" | "ORGANIZATION"
    organizations: (string)[]
    plans: (string)[]
    priorities: ("HIGHEST" | "HIGH" | "MEDIUM" | "LOW" | "LOWEST")[]
    reporter: string
    requestTypes: (string)[]
    sla: "ANY" | "AT_RISK" | "BREACHED"
    statuses: ("WAITING_FOR_SUPPORT" | "IN_PROGRESS" | "WAITING_FOR_CUSTOMER" | "WAITING_FOR_VENDOR" | "RESOLVED" | "CLOSED")[]
    teams: (string)[]
    text: string
    workCategories: ("SERVICE_REQUEST" | "INCIDENT" | "PROBLEM" | "CHANGE")[]
  }
  "com.example.backend.servicedesk.savedfilter.web.QueueFilterBody.Assignees": {
    me: boolean
    unassigned: boolean
    users: (string)[]
  }
  "com.example.backend.servicedesk.savedfilter.web.SavedFilterRequest": {
    filter: Schemas["com.example.backend.servicedesk.savedfilter.web.QueueFilterBody"]
    name: string
    shared: boolean
  }
  "com.example.backend.servicedesk.savedfilter.web.SavedFilterResponse": {
    filter: Schemas["com.example.backend.servicedesk.savedfilter.web.QueueFilterBody"]
    id: string
    mine: boolean
    name: string
    owner: Schemas["com.example.backend.servicedesk.savedfilter.web.SavedFilterResponse.Person"]
    shared: boolean
  }
  "com.example.backend.servicedesk.savedfilter.web.SavedFilterResponse.Person": {
    displayName: string
    id: string
  }
  "com.example.backend.servicedesk.servicefile.web.FileCustomer": {
    id: string
    kind: "ORGANIZATION" | "COMPANY"
  }
  "com.example.backend.servicedesk.servicefile.web.ServiceFileRequest": {
    attachmentId: string
    audience: "PUBLIC" | "CONTRACTED" | "CUSTOMERS" | "STAFF"
    customers: (Schemas["com.example.backend.servicedesk.servicefile.web.FileCustomer"])[]
    expiresAt?: string | null
    kind: "DAILY_REPORT" | "MONTHLY_REPORT" | "MANUAL" | "OTHER"
    title: string
  }
  "com.example.backend.servicedesk.servicefile.web.ServiceFileResponse": {
    approvalRequest?: string | null
    audience: "PUBLIC" | "CONTRACTED" | "CUSTOMERS" | "STAFF"
    contentType: string
    customers: (Schemas["com.example.backend.servicedesk.servicefile.web.FileCustomer"])[]
    expiresAt?: string | null
    fileName: string
    id: string
    kind: "DAILY_REPORT" | "MONTHLY_REPORT" | "MANUAL" | "OTHER"
    previewable: boolean
    size: number
    state: "AWAITING_APPROVAL" | "PUBLISHED" | "DECLINED"
    title: string
    uploadedAt: string
    uploader?: string | null
  }
  "com.example.backend.servicedesk.sla.web.GoalsBody": {
    goals: (Schemas["com.example.backend.servicedesk.sla.web.GoalsBody.Goal"])[]
  }
  "com.example.backend.servicedesk.sla.web.GoalsBody.Goal": {
    metricId: string
    priority: "HIGHEST" | "HIGH" | "MEDIUM" | "LOW" | "LOWEST"
    targetMinutes: number
  }
  "com.example.backend.servicedesk.sla.web.PlanSlaController.EntryResponse": {
    aroundTheClock: boolean
    goals: (Schemas["com.example.backend.servicedesk.sla.web.GoalsBody.Goal"])[]
    planId: string
    planName: string
    serviceName: string
  }
  "com.example.backend.servicedesk.sla.web.PlanSlaController.SettingsBody": {
    aroundTheClock: boolean
    goals: (Schemas["com.example.backend.servicedesk.sla.web.GoalsBody.Goal"])[]
  }
  "com.example.backend.servicedesk.sla.web.SlaMetricController.Goal": {
    priority: "HIGHEST" | "HIGH" | "MEDIUM" | "LOW" | "LOWEST"
    targetMinutes: number
  }
  "com.example.backend.servicedesk.sla.web.SlaMetricController.MetricBody": {
    goals: (Schemas["com.example.backend.servicedesk.sla.web.SlaMetricController.Goal"])[]
    id?: string | null
    name: string
    pausedIn: ("WAITING_FOR_SUPPORT" | "IN_PROGRESS" | "WAITING_FOR_CUSTOMER" | "WAITING_FOR_VENDOR" | "RESOLVED" | "CLOSED")[]
    startsOn: "REQUEST_CREATED" | "WORK_STARTED"
    stopsOn: "FIRST_REPLY" | "WORK_STARTED" | "RESOLVED"
  }
  "com.example.backend.servicedesk.sla.web.SlaMetricController.MetricsBody": {
    metrics: (Schemas["com.example.backend.servicedesk.sla.web.SlaMetricController.MetricBody"])[]
  }
  "com.example.backend.servicedesk.stafffield.web.StaffFieldController.AnswerBody": {
    value: string
  }
  "com.example.backend.servicedesk.stafffield.web.StaffFieldController.AnswerResponse": {
    id: string
    kind: "SHORT_TEXT" | "LONG_TEXT" | "SELECT" | "MULTI_SELECT" | "DATE" | "NUMBER" | "CHECKBOX" | "USER"
    label: string
    options: (string)[]
    value: string
  }
  "com.example.backend.servicedesk.stafffield.web.StaffFieldController.FieldBody": {
    id?: string | null
    kind: "SHORT_TEXT" | "LONG_TEXT" | "SELECT" | "MULTI_SELECT" | "DATE" | "NUMBER" | "CHECKBOX" | "USER"
    label: string
    options: (string)[]
  }
  "com.example.backend.servicedesk.stafffield.web.StaffFieldController.FieldResponse": {
    id: string
    kind: "SHORT_TEXT" | "LONG_TEXT" | "SELECT" | "MULTI_SELECT" | "DATE" | "NUMBER" | "CHECKBOX" | "USER"
    label: string
    options: (string)[]
  }
  "com.example.backend.servicedesk.stafffield.web.StaffFieldController.FieldsBody": {
    fields: (Schemas["com.example.backend.servicedesk.stafffield.web.StaffFieldController.FieldBody"])[]
  }
  "com.example.backend.servicedesk.task.web.TaskController.EntryResponse": {
    requestKey: string
    requestSummary: string
    task: Schemas["com.example.backend.servicedesk.task.web.TaskController.TaskResponse"]
  }
  "com.example.backend.servicedesk.task.web.TaskController.NewTaskBody": {
    assigneeId?: string | null
    teamId?: string | null
    title: string
  }
  "com.example.backend.servicedesk.task.web.TaskController.Person": {
    displayName: string
    id: string
  }
  "com.example.backend.servicedesk.task.web.TaskController.TaskBody": {
    assigneeId?: string | null
    status: "TODO" | "IN_PROGRESS" | "DONE"
    teamId?: string | null
    title: string
  }
  "com.example.backend.servicedesk.task.web.TaskController.TaskResponse": {
    assignee?: Schemas["com.example.backend.servicedesk.task.web.TaskController.Person"] | null
    completedAt?: string | null
    createdAt: string
    createdBy?: Schemas["com.example.backend.servicedesk.task.web.TaskController.Person"] | null
    id: string
    status: "TODO" | "IN_PROGRESS" | "DONE"
    team?: Schemas["com.example.backend.servicedesk.task.web.TaskController.Team"] | null
    title: string
  }
  "com.example.backend.servicedesk.task.web.TaskController.Team": {
    id: string
    name: string
  }
  "com.example.backend.servicedesk.task.web.TaskTemplateController.TemplateBody": {
    teamId?: string | null
    title: string
  }
  "com.example.backend.servicedesk.task.web.TaskTemplateController.TemplateResponse": {
    teamId?: string | null
    title: string
  }
  "com.example.backend.servicedesk.task.web.TaskTemplateController.TemplatesBody": {
    tasks: (Schemas["com.example.backend.servicedesk.task.web.TaskTemplateController.TemplateBody"])[]
  }
  "com.example.backend.servicedesk.vendor.web.VendorController.TicketBody": {
    reference: string
    vendorId: string
  }
  "com.example.backend.servicedesk.vendor.web.VendorController.TicketResponse": {
    reference: string
    vendor?: Schemas["com.example.backend.servicedesk.vendor.web.VendorController.VendorResponse"] | null
  }
  "com.example.backend.servicedesk.vendor.web.VendorController.VendorBody": {
    contact: string
    name: string
  }
  "com.example.backend.servicedesk.vendor.web.VendorController.VendorResponse": {
    contact: string
    id: string
    name: string
  }
  "com.example.backend.shared.domain.SettingChange": {
    after: string
    before: string
    field: string
  }
  "org.springframework.web.servlet.mvc.method.annotation.SseEmitter": {
    timeout?: number
  }
}

export interface Operations {
  "GET /.well-known/oauth-authorization-server": {
    path: never
    query: never
    body: never
    response: Schemas["com.example.backend.platform.identity.web.OAuthDiscoveryController.ServerMetadata"]
  }
  "GET /.well-known/oauth-protected-resource": {
    path: never
    query: never
    body: never
    response: Schemas["com.example.backend.platform.identity.web.OAuthDiscoveryController.ResourceMetadata"]
  }
  "GET /.well-known/oauth-protected-resource/api/mcp": {
    path: never
    query: never
    body: never
    response: Schemas["com.example.backend.platform.identity.web.OAuthDiscoveryController.ResourceMetadata"]
  }
  "PUT /api/account": {
    path: never
    query: never
    body: Schemas["com.example.backend.platform.identity.web.AccountController.NameBody"]
    response: Schemas["com.example.backend.platform.identity.web.UserResponse"]
  }
  "GET /api/account-setup/{token}": {
    path: {
      token: string
    }
    query: never
    body: never
    response: Schemas["com.example.backend.platform.identity.web.PasswordSetupController.SetupResponse"]
  }
  "POST /api/account-setup/{token}": {
    path: {
      token: string
    }
    query: never
    body: Schemas["com.example.backend.platform.identity.web.PasswordBody"]
    response: never
  }
  "GET /api/account/approval-delegate": {
    path: never
    query: never
    body: never
    response: Schemas["com.example.backend.servicedesk.delegation.web.ApprovalDelegationController.DelegationResponse"]
  }
  "PUT /api/account/approval-delegate": {
    path: never
    query: never
    body: Schemas["com.example.backend.servicedesk.delegation.web.ApprovalDelegationController.DelegateBody"]
    response: Schemas["com.example.backend.servicedesk.delegation.web.ApprovalDelegationController.DelegationResponse"]
  }
  "DELETE /api/account/approval-delegate": {
    path: never
    query: never
    body: never
    response: never
  }
  "PUT /api/account/password": {
    path: never
    query: never
    body: Schemas["com.example.backend.platform.identity.web.AccountController.PasswordChangeBody"]
    response: never
  }
  "GET /api/account/tokens": {
    path: never
    query: never
    body: never
    response: (Schemas["com.example.backend.platform.identity.web.ApiTokenController.TokenResponse"])[]
  }
  "POST /api/account/tokens": {
    path: never
    query: never
    body: Schemas["com.example.backend.platform.identity.web.ApiTokenController.NewTokenBody"]
    response: Schemas["com.example.backend.platform.identity.web.ApiTokenController.IssuedResponse"]
  }
  "DELETE /api/account/tokens/{id}": {
    path: {
      id: string
    }
    query: never
    body: never
    response: never
  }
  "POST /api/alert-intake/{secret}": {
    path: {
      secret: string
    }
    query: never
    body: Schemas["com.example.backend.alerting.alert.web.AlertIntakeController.AlertBody"]
    response: Schemas["com.example.backend.alerting.alert.web.AlertIntakeController.OutcomeResponse"]
  }
  "GET /api/alerts/{id}": {
    path: {
      id: string
    }
    query: never
    body: never
    response: Schemas["com.example.backend.alerting.alert.web.AlertController.AlertResponse"]
  }
  "POST /api/alerts/{id}/acknowledge": {
    path: {
      id: string
    }
    query: never
    body: never
    response: Schemas["com.example.backend.alerting.alert.web.AlertController.AlertResponse"]
  }
  "POST /api/alerts/{id}/close": {
    path: {
      id: string
    }
    query: never
    body: never
    response: Schemas["com.example.backend.alerting.alert.web.AlertController.AlertResponse"]
  }
  "POST /api/alerts/{id}/request": {
    path: {
      id: string
    }
    query: never
    body: Schemas["com.example.backend.alerting.alert.web.AlertController.RequestBodyOfAlert"]
    response: Schemas["com.example.backend.alerting.alert.web.AlertController.AlertResponse"]
  }
  "GET /api/announcements": {
    path: never
    query: never
    body: never
    response: (Schemas["com.example.backend.selfservice.announcement.web.AnnouncementController.ManagedAnnouncementResponse"])[]
  }
  "POST /api/announcements": {
    path: never
    query: never
    body: Schemas["com.example.backend.selfservice.announcement.web.AnnouncementController.AnnouncementBody"]
    response: Schemas["com.example.backend.selfservice.announcement.web.AnnouncementController.ManagedAnnouncementResponse"]
  }
  "PUT /api/announcements/{id}": {
    path: {
      id: string
    }
    query: never
    body: Schemas["com.example.backend.selfservice.announcement.web.AnnouncementController.AnnouncementBody"]
    response: Schemas["com.example.backend.selfservice.announcement.web.AnnouncementController.ManagedAnnouncementResponse"]
  }
  "DELETE /api/announcements/{id}": {
    path: {
      id: string
    }
    query: never
    body: never
    response: never
  }
  "POST /api/announcements/{id}/mail": {
    path: {
      id: string
    }
    query: never
    body: never
    response: Schemas["com.example.backend.selfservice.announcement.web.AnnouncementController.MailResponse"]
  }
  "GET /api/announcements/current": {
    path: never
    query: {
      itService?: string | null
    }
    body: never
    response: (Schemas["com.example.backend.selfservice.announcement.web.AnnouncementController.AnnouncementResponse"])[]
  }
  "GET /api/approvals": {
    path: never
    query: never
    body: never
    response: (Schemas["com.example.backend.servicedesk.request.web.RequestResponse"])[]
  }
  "GET /api/asset-types": {
    path: never
    query: never
    body: never
    response: (Schemas["com.example.backend.configuration.asset.web.AssetTypeResponse"])[]
  }
  "POST /api/asset-types": {
    path: never
    query: never
    body: Schemas["com.example.backend.configuration.asset.web.AssetTypeBody"]
    response: Schemas["com.example.backend.configuration.asset.web.AssetTypeResponse"]
  }
  "PUT /api/asset-types/{id}": {
    path: {
      id: string
    }
    query: never
    body: Schemas["com.example.backend.configuration.asset.web.AssetTypeBody"]
    response: Schemas["com.example.backend.configuration.asset.web.AssetTypeResponse"]
  }
  "DELETE /api/asset-types/{id}": {
    path: {
      id: string
    }
    query: never
    body: never
    response: never
  }
  "GET /api/assets": {
    path: never
    query: {
      q?: string
      type?: string | null
    }
    body: never
    response: (Schemas["com.example.backend.configuration.asset.web.AssetResponse"])[]
  }
  "POST /api/assets": {
    path: never
    query: never
    body: Schemas["com.example.backend.configuration.asset.web.AssetRequest"]
    response: Schemas["com.example.backend.configuration.asset.web.AssetResponse"]
  }
  "GET /api/assets/{id}": {
    path: {
      id: string
    }
    query: never
    body: never
    response: Schemas["com.example.backend.configuration.asset.web.AssetResponse"]
  }
  "PUT /api/assets/{id}": {
    path: {
      id: string
    }
    query: never
    body: Schemas["com.example.backend.configuration.asset.web.AssetRequest"]
    response: Schemas["com.example.backend.configuration.asset.web.AssetResponse"]
  }
  "DELETE /api/assets/{id}": {
    path: {
      id: string
    }
    query: never
    body: never
    response: never
  }
  "GET /api/assets/{id}/impact": {
    path: {
      id: string
    }
    query: never
    body: never
    response: Schemas["com.example.backend.configuration.asset.web.ImpactController.ImpactResponse"]
  }
  "GET /api/assets/{id}/relations": {
    path: {
      id: string
    }
    query: never
    body: never
    response: (Schemas["com.example.backend.configuration.asset.web.AssetRelationController.RelationResponse"])[]
  }
  "POST /api/assets/{id}/relations": {
    path: {
      id: string
    }
    query: never
    body: Schemas["com.example.backend.configuration.asset.web.AssetRelationController.RelationBody"]
    response: Schemas["com.example.backend.configuration.asset.web.AssetRelationController.RelationResponse"]
  }
  "DELETE /api/assets/{id}/relations/{relationId}": {
    path: {
      id: string
      relationId: string
    }
    query: never
    body: never
    response: never
  }
  "GET /api/assets/{id}/requests": {
    path: {
      id: string
    }
    query: never
    body: never
    response: (Schemas["com.example.backend.servicedesk.request.web.RequestResponse"])[]
  }
  "GET /api/assets/{id}/services": {
    path: {
      id: string
    }
    query: never
    body: never
    response: (Schemas["com.example.backend.configuration.asset.web.ServiceAssetController.SupportedService"])[]
  }
  "POST /api/assets/import": {
    path: never
    query: never
    body: Schemas["com.example.backend.configuration.asset.web.AssetImportController.ImportBody"]
    response: Schemas["com.example.backend.configuration.asset.web.AssetImportController.ImportResponse"]
  }
  "POST /api/assets/import/check": {
    path: never
    query: never
    body: Schemas["com.example.backend.configuration.asset.web.AssetImportController.ImportBody"]
    response: Schemas["com.example.backend.configuration.asset.web.AssetImportController.ImportResponse"]
  }
  "GET /api/assets/mine": {
    path: never
    query: never
    body: never
    response: (Schemas["com.example.backend.configuration.asset.web.MyAssetController.MyAssetResponse"])[]
  }
  "GET /api/assistant": {
    path: never
    query: never
    body: never
    response: Schemas["com.example.backend.integration.assistant.application.AssistantStatus"]
  }
  "POST /api/assistant/replies": {
    path: never
    query: never
    body: Schemas["com.example.backend.integration.assistant.web.AssistantController.Question"]
    response: never
  }
  "POST /api/attachments": {
    path: never
    query: never
    body: {
      file: string
    }
    response: Schemas["com.example.backend.servicedesk.request.web.AttachmentResponse"]
  }
  "GET /api/attachments/{id}": {
    path: {
      id: string
    }
    query: never
    body: never
    response: string
  }
  "GET /api/attachments/{id}/preview": {
    path: {
      id: string
    }
    query: never
    body: never
    response: string
  }
  "GET /api/audit-log": {
    path: never
    query: {
      area?: "USERS" | "ASSETS" | "HELP_CENTER" | "SERVICES" | null
      before?: string | null
    }
    body: never
    response: Schemas["com.example.backend.analytics.audit.web.AuditLogController.PageResponse"]
  }
  "GET /api/auth/me": {
    path: never
    query: never
    body: never
    response: Schemas["com.example.backend.platform.identity.web.UserResponse"]
  }
  "GET /api/branding": {
    path: never
    query: never
    body: never
    response: Schemas["com.example.backend.platform.branding.web.BrandingController.BrandingResponse"]
  }
  "GET /api/branding/logo": {
    path: never
    query: never
    body: never
    response: string
  }
  "GET /api/change-freezes": {
    path: never
    query: {
      from: string
      to: string
    }
    body: never
    response: (Schemas["com.example.backend.itsm.change.web.ChangeFreezeController.FreezeResponse"])[]
  }
  "POST /api/change-freezes": {
    path: never
    query: never
    body: Schemas["com.example.backend.itsm.change.web.ChangeFreezeController.FreezeBody"]
    response: Schemas["com.example.backend.itsm.change.web.ChangeFreezeController.FreezeResponse"]
  }
  "DELETE /api/change-freezes/{id}": {
    path: {
      id: string
    }
    query: never
    body: never
    response: never
  }
  "GET /api/changes": {
    path: never
    query: {
      from: string
      to: string
    }
    body: never
    response: (Schemas["com.example.backend.servicedesk.request.web.ScheduledChangeResponse"])[]
  }
  "GET /api/contract-parties": {
    path: never
    query: never
    body: never
    response: (Schemas["com.example.backend.configuration.contract.web.ContractController.PartyResponse"])[]
  }
  "POST /api/contracts": {
    path: never
    query: never
    body: Schemas["com.example.backend.configuration.contract.web.ContractController.NewContractBody"]
    response: Schemas["com.example.backend.configuration.contract.web.ContractController.ContractResponse"]
  }
  "PUT /api/contracts/{id}": {
    path: {
      id: string
    }
    query: never
    body: Schemas["com.example.backend.configuration.contract.web.ContractController.PeriodBody"]
    response: Schemas["com.example.backend.configuration.contract.web.ContractController.ContractResponse"]
  }
  "DELETE /api/contracts/{id}": {
    path: {
      id: string
    }
    query: never
    body: never
    response: never
  }
  "PUT /api/contracts/{id}/terms": {
    path: {
      id: string
    }
    query: never
    body: Schemas["com.example.backend.configuration.contract.web.ContractController.TermsBody"]
    response: Schemas["com.example.backend.configuration.contract.web.ContractController.ContractResponse"]
  }
  "GET /api/contracts/mine": {
    path: never
    query: never
    body: never
    response: (Schemas["com.example.backend.configuration.contract.web.ContractController.ContractResponse"])[]
  }
  "GET /api/customer-companies": {
    path: never
    query: never
    body: never
    response: (Schemas["com.example.backend.platform.organization.web.CustomerCompanyResponse"])[]
  }
  "POST /api/customer-companies": {
    path: never
    query: never
    body: Schemas["com.example.backend.platform.organization.web.CustomerCompanyRequest"]
    response: Schemas["com.example.backend.platform.organization.web.CustomerCompanyResponse"]
  }
  "PUT /api/customer-companies/{id}": {
    path: {
      id: string
    }
    query: never
    body: Schemas["com.example.backend.platform.organization.web.CustomerCompanyRequest"]
    response: Schemas["com.example.backend.platform.organization.web.CustomerCompanyResponse"]
  }
  "DELETE /api/customer-companies/{id}": {
    path: {
      id: string
    }
    query: never
    body: never
    response: never
  }
  "GET /api/customer-companies/{id}/contracts": {
    path: {
      id: string
    }
    query: never
    body: never
    response: (Schemas["com.example.backend.configuration.contract.web.ContractController.ContractResponse"])[]
  }
  "GET /api/customer-companies/{id}/maintenance-windows": {
    path: {
      id: string
    }
    query: never
    body: never
    response: Schemas["com.example.backend.itsm.maintenancewindow.web.MaintenanceWindowController.WindowsBody"]
  }
  "PUT /api/customer-companies/{id}/maintenance-windows": {
    path: {
      id: string
    }
    query: never
    body: Schemas["com.example.backend.itsm.maintenancewindow.web.MaintenanceWindowController.WindowsBody"]
    response: Schemas["com.example.backend.itsm.maintenancewindow.web.MaintenanceWindowController.WindowsBody"]
  }
  "GET /api/customer-companies/{id}/monthly-report": {
    path: {
      id: string
    }
    query: never
    body: never
    response: Schemas["com.example.backend.analytics.monthlyreport.web.MonthlyReportController.SettingResponse"]
  }
  "PUT /api/customer-companies/{id}/monthly-report": {
    path: {
      id: string
    }
    query: never
    body: Schemas["com.example.backend.analytics.monthlyreport.web.MonthlyReportController.ScheduleBody"]
    response: Schemas["com.example.backend.analytics.monthlyreport.web.MonthlyReportController.ScheduleResponse"]
  }
  "DELETE /api/customer-companies/{id}/monthly-report": {
    path: {
      id: string
    }
    query: never
    body: never
    response: never
  }
  "GET /api/customer-companies/{id}/report": {
    path: {
      id: string
    }
    query: {
      from: string
      to: string
    }
    body: never
    response: Schemas["com.example.backend.analytics.report.web.CustomerReportResponse"]
  }
  "POST /api/customer-companies/import": {
    path: never
    query: never
    body: Schemas["com.example.backend.platform.organization.web.CustomerImportController.ImportBody"]
    response: Schemas["com.example.backend.platform.organization.web.CustomerImportController.ImportResponse"]
  }
  "POST /api/customer-companies/import/check": {
    path: never
    query: never
    body: Schemas["com.example.backend.platform.organization.web.CustomerImportController.ImportBody"]
    response: Schemas["com.example.backend.platform.organization.web.CustomerImportController.ImportResponse"]
  }
  "GET /api/customer-companies/mine": {
    path: never
    query: never
    body: never
    response: (Schemas["com.example.backend.platform.organization.web.CustomerCompanyController.MyCompanyResponse"])[]
  }
  "GET /api/customer-reports/mine": {
    path: never
    query: {
      from: string
      to: string
    }
    body: never
    response: Schemas["com.example.backend.analytics.report.web.CustomerReportResponse"]
  }
  "GET /api/customer-scopes": {
    path: never
    query: never
    body: never
    response: (Schemas["com.example.backend.platform.organization.domain.CustomerScope"])[]
  }
  "GET /api/customers": {
    path: never
    query: {
      text?: string
    }
    body: never
    response: (Schemas["com.example.backend.servicedesk.onbehalf.web.BehalfRequestController.CustomerResponse"])[]
  }
  "GET /api/departments": {
    path: never
    query: never
    body: never
    response: (Schemas["com.example.backend.platform.department.web.DepartmentController.DepartmentResponse"])[]
  }
  "POST /api/departments": {
    path: never
    query: never
    body: Schemas["com.example.backend.platform.department.web.DepartmentController.DepartmentBody"]
    response: Schemas["com.example.backend.platform.department.web.DepartmentController.DepartmentResponse"]
  }
  "GET /api/departments/{id}": {
    path: {
      id: string
    }
    query: never
    body: never
    response: Schemas["com.example.backend.platform.department.web.DepartmentController.DepartmentResponse"]
  }
  "PUT /api/departments/{id}": {
    path: {
      id: string
    }
    query: never
    body: Schemas["com.example.backend.platform.department.web.DepartmentController.DepartmentBody"]
    response: Schemas["com.example.backend.platform.department.web.DepartmentController.DepartmentResponse"]
  }
  "DELETE /api/departments/{id}": {
    path: {
      id: string
    }
    query: never
    body: never
    response: never
  }
  "GET /api/departments/{id}/calendar": {
    path: {
      id: string
    }
    query: never
    body: never
    response: Schemas["com.example.backend.platform.department.web.CalendarResponse"]
  }
  "PUT /api/departments/{id}/calendar": {
    path: {
      id: string
    }
    query: never
    body: Schemas["com.example.backend.platform.department.web.CalendarRequest"]
    response: Schemas["com.example.backend.platform.department.web.CalendarResponse"]
  }
  "GET /api/departments/{id}/documents": {
    path: {
      id: string
    }
    query: never
    body: never
    response: (Schemas["com.example.backend.platform.department.web.DepartmentDocumentController.DocumentResponse"])[]
  }
  "POST /api/departments/{id}/documents": {
    path: {
      id: string
    }
    query: {
      title?: string
    }
    body: {
      file: string
    }
    response: Schemas["com.example.backend.platform.department.web.DepartmentDocumentController.DocumentResponse"]
  }
  "GET /api/departments/{id}/documents/{documentId}": {
    path: {
      id: string
      documentId: string
    }
    query: never
    body: never
    response: string
  }
  "DELETE /api/departments/{id}/documents/{documentId}": {
    path: {
      id: string
      documentId: string
    }
    query: never
    body: never
    response: never
  }
  "GET /api/departments/{id}/escalation": {
    path: {
      id: string
    }
    query: never
    body: never
    response: Schemas["com.example.backend.alerting.alert.web.EscalationController.EscalationResponse"]
  }
  "PUT /api/departments/{id}/escalation": {
    path: {
      id: string
    }
    query: never
    body: Schemas["com.example.backend.alerting.alert.web.EscalationController.EscalationBody"]
    response: Schemas["com.example.backend.alerting.alert.web.EscalationController.EscalationResponse"]
  }
  "GET /api/departments/{id}/on-call": {
    path: {
      id: string
    }
    query: never
    body: never
    response: Schemas["com.example.backend.alerting.oncall.web.OnCallController.ScheduleResponse"]
  }
  "PUT /api/departments/{id}/on-call": {
    path: {
      id: string
    }
    query: never
    body: Schemas["com.example.backend.alerting.oncall.web.OnCallController.RotationBody"]
    response: Schemas["com.example.backend.alerting.oncall.web.OnCallController.ScheduleResponse"]
  }
  "DELETE /api/departments/{id}/on-call": {
    path: {
      id: string
    }
    query: never
    body: never
    response: never
  }
  "GET /api/departments/{id}/teams": {
    path: {
      id: string
    }
    query: never
    body: never
    response: (Schemas["com.example.backend.platform.team.web.TeamController.TeamResponse"])[]
  }
  "POST /api/departments/{id}/teams": {
    path: {
      id: string
    }
    query: never
    body: Schemas["com.example.backend.platform.team.web.TeamController.TeamBody"]
    response: Schemas["com.example.backend.platform.team.web.TeamController.TeamResponse"]
  }
  "GET /api/help-center/search": {
    path: never
    query: {
      q?: string
    }
    body: never
    response: Schemas["com.example.backend.selfservice.helpcenter.web.HelpCenterController.SearchResponse"]
  }
  "POST /api/inbound-mail": {
    path: never
    query: never
    body: never
    response: Schemas["com.example.backend.integration.intake.web.MailOutcomeResponse"]
  }
  "GET /api/known-errors": {
    path: never
    query: {
      q?: string
    }
    body: never
    response: (Schemas["com.example.backend.itsm.problem.web.ProblemRecordController.KnownErrorResponse"])[]
  }
  "GET /api/labels": {
    path: never
    query: {
      prefix?: string
    }
    body: never
    response: (string)[]
  }
  "GET /api/legal-holds": {
    path: never
    query: never
    body: never
    response: (Schemas["com.example.backend.servicedesk.retention.web.RetentionController.HoldResponse"])[]
  }
  "POST /api/legal-holds": {
    path: never
    query: never
    body: Schemas["com.example.backend.servicedesk.retention.web.RetentionController.HoldBody"]
    response: (Schemas["com.example.backend.servicedesk.retention.web.RetentionController.HoldResponse"])[]
  }
  "DELETE /api/legal-holds/{id}": {
    path: {
      id: string
    }
    query: never
    body: never
    response: (Schemas["com.example.backend.servicedesk.retention.web.RetentionController.HoldResponse"])[]
  }
  "GET /api/major-incidents": {
    path: never
    query: never
    body: never
    response: (Schemas["com.example.backend.itsm.majorincident.web.MajorIncidentController.DeclaredResponse"])[]
  }
  "GET /api/me/digest": {
    path: never
    query: never
    body: never
    response: Schemas["com.example.backend.integration.digest.web.DigestController.DigestResponse"]
  }
  "PUT /api/me/digest": {
    path: never
    query: never
    body: Schemas["com.example.backend.integration.digest.web.DigestController.SettingBody"]
    response: Schemas["com.example.backend.integration.digest.web.DigestController.SettingResponse"]
  }
  "DELETE /api/me/digest": {
    path: never
    query: never
    body: never
    response: never
  }
  "GET /api/oauth/authorizations": {
    path: never
    query: {
      client_id: string
      redirect_uri: string
      response_type: string
      code_challenge: string
      code_challenge_method: string
      state?: string | null
    }
    body: never
    response: Schemas["com.example.backend.platform.identity.web.OAuthAuthorizationController.ClientResponse"]
  }
  "POST /api/oauth/authorizations": {
    path: never
    query: {
      client_id: string
      redirect_uri: string
      response_type: string
      code_challenge: string
      code_challenge_method: string
      state?: string | null
    }
    body: Schemas["com.example.backend.platform.identity.web.OAuthAuthorizationController.DecisionBody"]
    response: Schemas["com.example.backend.platform.identity.web.OAuthAuthorizationController.DecisionResponse"]
  }
  "POST /api/oauth/clients": {
    path: never
    query: never
    body: Schemas["com.example.backend.platform.identity.web.OAuthClientController.RegistrationBody"]
    response: Schemas["com.example.backend.platform.identity.web.OAuthClientController.RegisteredClient"]
  }
  "POST /api/oauth/token": {
    path: never
    query: never
    body: never
    response: Record<string, unknown>
  }
  "GET /api/organizations": {
    path: never
    query: never
    body: never
    response: (Schemas["com.example.backend.platform.itservice.web.OrganizationReachController.OrganizationRef"])[]
  }
  "POST /api/organizations": {
    path: never
    query: never
    body: Schemas["com.example.backend.platform.organization.web.NewOrganizationRequest"]
    response: Schemas["com.example.backend.platform.organization.web.OrganizationResponse"]
  }
  "PUT /api/organizations/{id}": {
    path: {
      id: string
    }
    query: never
    body: Schemas["com.example.backend.platform.organization.web.OrganizationRequest"]
    response: Schemas["com.example.backend.platform.organization.web.OrganizationResponse"]
  }
  "DELETE /api/organizations/{id}": {
    path: {
      id: string
    }
    query: never
    body: never
    response: never
  }
  "PUT /api/organizations/{id}/company": {
    path: {
      id: string
    }
    query: never
    body: Schemas["com.example.backend.platform.organization.web.MoveRequest"]
    response: Schemas["com.example.backend.platform.organization.web.OrganizationResponse"]
  }
  "POST /api/organizations/{id}/invitations": {
    path: {
      id: string
    }
    query: never
    body: Schemas["com.example.backend.platform.organization.web.CustomerInvitationController.InvitationBody"]
    response: Schemas["com.example.backend.platform.organization.web.CustomerInvitationController.InvitedResponse"]
  }
  "GET /api/organizations/{id}/members": {
    path: {
      id: string
    }
    query: never
    body: never
    response: (Schemas["com.example.backend.platform.organization.web.MemberResponse"])[]
  }
  "POST /api/organizations/{id}/members": {
    path: {
      id: string
    }
    query: never
    body: Schemas["com.example.backend.platform.organization.web.MemberRequest"]
    response: Schemas["com.example.backend.platform.organization.web.MemberResponse"]
  }
  "DELETE /api/organizations/{id}/members/{userId}": {
    path: {
      id: string
      userId: string
    }
    query: never
    body: never
    response: never
  }
  "GET /api/organizations/invitable": {
    path: never
    query: never
    body: never
    response: (Schemas["com.example.backend.platform.organization.web.CustomerInvitationController.InvitableResponse"])[]
  }
  "GET /api/organizations/mine": {
    path: never
    query: never
    body: never
    response: (Schemas["com.example.backend.platform.organization.web.OrganizationResponse"])[]
  }
  "POST /api/password-reset": {
    path: never
    query: never
    body: Schemas["com.example.backend.platform.identity.web.PasswordResetController.ResetBody"]
    response: never
  }
  "GET /api/queue": {
    path: never
    query: {
      itService?: (string)[] | null
      requestType?: (string)[] | null
      workCategory?: ("SERVICE_REQUEST" | "INCIDENT" | "PROBLEM" | "CHANGE")[] | null
      status?: ("WAITING_FOR_SUPPORT" | "IN_PROGRESS" | "WAITING_FOR_CUSTOMER" | "WAITING_FOR_VENDOR" | "RESOLVED" | "CLOSED")[] | null
      priority?: ("HIGHEST" | "HIGH" | "MEDIUM" | "LOW" | "LOWEST")[] | null
      assignee?: (string)[] | null
      team?: (string)[] | null
      organization?: (string)[] | null
      plan?: (string)[] | null
      sla?: "ANY" | "AT_RISK" | "BREACHED" | null
      label?: (string)[] | null
      text?: string | null
      reporter?: string | null
      createdWithinDays?: number | null
      notUpdatedForDays?: number | null
      order?: "RECENTLY_UPDATED" | "LEAST_RECENTLY_UPDATED" | "NEWEST" | "OLDEST" | "PRIORITY" | "ORGANIZATION" | null
    }
    body: never
    response: (Schemas["com.example.backend.servicedesk.request.web.RequestResponse"])[]
  }
  "POST /api/queue/bulk": {
    path: never
    query: never
    body: Schemas["com.example.backend.servicedesk.bulk.web.BulkRequest"]
    response: Schemas["com.example.backend.servicedesk.bulk.web.BulkController.Outcome"]
  }
  "GET /api/queue/export": {
    path: never
    query: {
      itService?: (string)[] | null
      requestType?: (string)[] | null
      workCategory?: ("SERVICE_REQUEST" | "INCIDENT" | "PROBLEM" | "CHANGE")[] | null
      status?: ("WAITING_FOR_SUPPORT" | "IN_PROGRESS" | "WAITING_FOR_CUSTOMER" | "WAITING_FOR_VENDOR" | "RESOLVED" | "CLOSED")[] | null
      priority?: ("HIGHEST" | "HIGH" | "MEDIUM" | "LOW" | "LOWEST")[] | null
      assignee?: (string)[] | null
      team?: (string)[] | null
      organization?: (string)[] | null
      plan?: (string)[] | null
      sla?: "ANY" | "AT_RISK" | "BREACHED" | null
      label?: (string)[] | null
      text?: string | null
      reporter?: string | null
      createdWithinDays?: number | null
      notUpdatedForDays?: number | null
      order?: "RECENTLY_UPDATED" | "LEAST_RECENTLY_UPDATED" | "NEWEST" | "OLDEST" | "PRIORITY" | "ORGANIZATION" | null
      zone?: string
    }
    body: never
    response: string
  }
  "GET /api/queue/filters": {
    path: never
    query: never
    body: never
    response: (Schemas["com.example.backend.servicedesk.savedfilter.web.SavedFilterResponse"])[]
  }
  "POST /api/queue/filters": {
    path: never
    query: never
    body: Schemas["com.example.backend.servicedesk.savedfilter.web.SavedFilterRequest"]
    response: Schemas["com.example.backend.servicedesk.savedfilter.web.SavedFilterResponse"]
  }
  "PUT /api/queue/filters/{id}": {
    path: {
      id: string
    }
    query: never
    body: Schemas["com.example.backend.servicedesk.savedfilter.web.SavedFilterRequest"]
    response: Schemas["com.example.backend.servicedesk.savedfilter.web.SavedFilterResponse"]
  }
  "DELETE /api/queue/filters/{id}": {
    path: {
      id: string
    }
    query: never
    body: never
    response: never
  }
  "GET /api/reply-approvals": {
    path: never
    query: never
    body: never
    response: (Schemas["com.example.backend.servicedesk.replyapproval.web.HeldReplyResponse"])[]
  }
  "GET /api/request-keys/{givenKey}": {
    path: {
      givenKey: string
    }
    query: never
    body: never
    response: Schemas["com.example.backend.servicedesk.requestmove.web.RequestMoveController.KeyResponse"]
  }
  "GET /api/requests/{key}": {
    path: {
      key: string
    }
    query: never
    body: never
    response: Schemas["com.example.backend.servicedesk.request.web.RequestResponse"]
  }
  "GET /api/requests/{key}/activity": {
    path: {
      key: string
    }
    query: never
    body: never
    response: (Schemas["com.example.backend.servicedesk.request.web.ActivityResponse"])[]
  }
  "GET /api/requests/{key}/announcements": {
    path: {
      key: string
    }
    query: never
    body: never
    response: (Schemas["com.example.backend.itsm.requestannouncement.web.RequestAnnouncementController.AnnouncementResponse"])[]
  }
  "POST /api/requests/{key}/announcements": {
    path: {
      key: string
    }
    query: never
    body: Schemas["com.example.backend.itsm.requestannouncement.web.RequestAnnouncementController.AnnouncementBody"]
    response: Schemas["com.example.backend.itsm.requestannouncement.web.RequestAnnouncementController.AnnouncementResponse"]
  }
  "POST /api/requests/{key}/approval": {
    path: {
      key: string
    }
    query: never
    body: Schemas["com.example.backend.servicedesk.request.web.DecisionRequest"]
    response: Schemas["com.example.backend.servicedesk.request.web.RequestResponse"]
  }
  "POST /api/requests/{key}/approval/approvers": {
    path: {
      key: string
    }
    query: never
    body: Schemas["com.example.backend.servicedesk.approver.web.ApproverController.ApproverBody"]
    response: Schemas["com.example.backend.servicedesk.approver.web.ApproverController.ApprovalResponse"]
  }
  "DELETE /api/requests/{key}/approval/approvers/{userId}": {
    path: {
      key: string
      userId: string
    }
    query: never
    body: never
    response: Schemas["com.example.backend.servicedesk.approver.web.ApproverController.ApprovalResponse"]
  }
  "GET /api/requests/{key}/articles": {
    path: {
      key: string
    }
    query: never
    body: never
    response: (Schemas["com.example.backend.servicedesk.requestarticle.web.ArticleCaptureController.ArticleResponse"])[]
  }
  "POST /api/requests/{key}/articles": {
    path: {
      key: string
    }
    query: never
    body: never
    response: Schemas["com.example.backend.servicedesk.requestarticle.web.ArticleCaptureController.ArticleResponse"]
  }
  "GET /api/requests/{key}/assets": {
    path: {
      key: string
    }
    query: never
    body: never
    response: (Schemas["com.example.backend.servicedesk.request.web.LinkedAssetResponse"])[]
  }
  "PUT /api/requests/{key}/assets": {
    path: {
      key: string
    }
    query: never
    body: Schemas["com.example.backend.servicedesk.request.web.AssetLinksRequest"]
    response: (Schemas["com.example.backend.servicedesk.request.web.LinkedAssetResponse"])[]
  }
  "PUT /api/requests/{key}/assignee": {
    path: {
      key: string
    }
    query: never
    body: Schemas["com.example.backend.servicedesk.request.web.AssignRequest"]
    response: Schemas["com.example.backend.servicedesk.request.web.RequestResponse"]
  }
  "GET /api/requests/{key}/attachments": {
    path: {
      key: string
    }
    query: never
    body: never
    response: (Schemas["com.example.backend.servicedesk.request.web.AttachmentResponse"])[]
  }
  "PUT /api/requests/{key}/change-plan": {
    path: {
      key: string
    }
    query: never
    body: Schemas["com.example.backend.servicedesk.request.web.ChangePlanRequest"]
    response: Schemas["com.example.backend.servicedesk.request.web.RequestResponse"]
  }
  "GET /api/requests/{key}/change-record": {
    path: {
      key: string
    }
    query: never
    body: never
    response: Schemas["com.example.backend.itsm.change.web.ChangeRecordController.ChangeRecordResponse"]
  }
  "PUT /api/requests/{key}/change-record": {
    path: {
      key: string
    }
    query: never
    body: Schemas["com.example.backend.itsm.change.web.ChangeRecordController.ChangeRecordBody"]
    response: Schemas["com.example.backend.itsm.change.web.ChangeRecordController.ChangeRecordResponse"]
  }
  "PUT /api/requests/{key}/change-record/review": {
    path: {
      key: string
    }
    query: never
    body: Schemas["com.example.backend.itsm.change.web.ChangeRecordController.ChangeReviewBody"]
    response: Schemas["com.example.backend.itsm.change.web.ChangeRecordController.ChangeRecordResponse"]
  }
  "POST /api/requests/{key}/comments": {
    path: {
      key: string
    }
    query: never
    body: Schemas["com.example.backend.servicedesk.request.web.CommentRequest"]
    response: Schemas["com.example.backend.servicedesk.request.web.ActivityResponse"]
  }
  "PUT /api/requests/{key}/comments/{id}": {
    path: {
      key: string
      id: string
    }
    query: never
    body: Schemas["com.example.backend.servicedesk.commentedit.web.CommentEditController.EditBody"]
    response: never
  }
  "DELETE /api/requests/{key}/comments/{id}": {
    path: {
      key: string
      id: string
    }
    query: never
    body: never
    response: never
  }
  "POST /api/requests/{key}/comments/{id}/approval": {
    path: {
      key: string
      id: string
    }
    query: never
    body: Schemas["com.example.backend.servicedesk.replyapproval.web.ReplyDecisionRequest"]
    response: never
  }
  "GET /api/requests/{key}/destinations": {
    path: {
      key: string
    }
    query: never
    body: never
    response: (Schemas["com.example.backend.servicedesk.requestmove.web.RequestMoveController.DestinationResponse"])[]
  }
  "GET /api/requests/{key}/intake": {
    path: {
      key: string
    }
    query: never
    body: never
    response: Schemas["com.example.backend.servicedesk.intakeservice.web.IntakeServiceController.IntakeResponse"]
  }
  "PUT /api/requests/{key}/labels": {
    path: {
      key: string
    }
    query: never
    body: Schemas["com.example.backend.servicedesk.request.web.LabelsRequest"]
    response: Schemas["com.example.backend.servicedesk.request.web.RequestResponse"]
  }
  "GET /api/requests/{key}/links": {
    path: {
      key: string
    }
    query: never
    body: never
    response: (Schemas["com.example.backend.servicedesk.link.web.RequestLinkResponse"])[]
  }
  "POST /api/requests/{key}/links": {
    path: {
      key: string
    }
    query: never
    body: Schemas["com.example.backend.servicedesk.link.web.LinkRequest"]
    response: (Schemas["com.example.backend.servicedesk.link.web.RequestLinkResponse"])[]
  }
  "DELETE /api/requests/{key}/links/{id}": {
    path: {
      key: string
      id: string
    }
    query: never
    body: never
    response: (Schemas["com.example.backend.servicedesk.link.web.RequestLinkResponse"])[]
  }
  "GET /api/requests/{key}/maintenance-windows": {
    path: {
      key: string
    }
    query: never
    body: never
    response: (Schemas["com.example.backend.itsm.maintenancewindow.web.MaintenanceWindowController.AffectedCompanyResponse"])[]
  }
  "GET /api/requests/{key}/major-incident": {
    path: {
      key: string
    }
    query: never
    body: never
    response: Schemas["com.example.backend.itsm.majorincident.web.MajorIncidentController.OfRequest"]
  }
  "PUT /api/requests/{key}/major-incident": {
    path: {
      key: string
    }
    query: never
    body: never
    response: Schemas["com.example.backend.itsm.majorincident.web.MajorIncidentController.IncidentResponse"]
  }
  "DELETE /api/requests/{key}/major-incident": {
    path: {
      key: string
    }
    query: never
    body: never
    response: never
  }
  "PUT /api/requests/{key}/major-incident/review": {
    path: {
      key: string
    }
    query: never
    body: Schemas["com.example.backend.itsm.majorincident.web.MajorIncidentController.ReviewBody"]
    response: Schemas["com.example.backend.itsm.majorincident.web.MajorIncidentController.IncidentResponse"]
  }
  "POST /api/requests/{key}/move": {
    path: {
      key: string
    }
    query: never
    body: Schemas["com.example.backend.servicedesk.requestmove.web.RequestMoveController.MoveBody"]
    response: Schemas["com.example.backend.servicedesk.requestmove.web.RequestMoveController.KeyResponse"]
  }
  "GET /api/requests/{key}/participants": {
    path: {
      key: string
    }
    query: never
    body: never
    response: (Schemas["com.example.backend.servicedesk.participant.web.RequestPeopleController.PersonResponse"])[]
  }
  "POST /api/requests/{key}/participants": {
    path: {
      key: string
    }
    query: never
    body: Schemas["com.example.backend.servicedesk.participant.web.RequestPeopleController.PersonBody"]
    response: (Schemas["com.example.backend.servicedesk.participant.web.RequestPeopleController.PersonResponse"])[]
  }
  "DELETE /api/requests/{key}/participants/{userId}": {
    path: {
      key: string
      userId: string
    }
    query: never
    body: never
    response: (Schemas["com.example.backend.servicedesk.participant.web.RequestPeopleController.PersonResponse"])[]
  }
  "DELETE /api/requests/{key}/participants/emails/{email}": {
    path: {
      key: string
      email: string
    }
    query: never
    body: never
    response: (Schemas["com.example.backend.servicedesk.participant.web.RequestPeopleController.PersonResponse"])[]
  }
  "PUT /api/requests/{key}/priority": {
    path: {
      key: string
    }
    query: never
    body: Schemas["com.example.backend.servicedesk.request.web.PriorityRequest"]
    response: Schemas["com.example.backend.servicedesk.request.web.RequestResponse"]
  }
  "GET /api/requests/{key}/problem-record": {
    path: {
      key: string
    }
    query: never
    body: never
    response: Schemas["com.example.backend.itsm.problem.web.ProblemRecordController.ProblemRecordBody"]
  }
  "PUT /api/requests/{key}/problem-record": {
    path: {
      key: string
    }
    query: never
    body: Schemas["com.example.backend.itsm.problem.web.ProblemRecordController.ProblemRecordBody"]
    response: Schemas["com.example.backend.itsm.problem.web.ProblemRecordController.ProblemRecordBody"]
  }
  "POST /api/requests/{key}/reopen": {
    path: {
      key: string
    }
    query: never
    body: never
    response: Schemas["com.example.backend.servicedesk.request.web.RequestResponse"]
  }
  "POST /api/requests/{key}/replies": {
    path: {
      key: string
    }
    query: never
    body: Schemas["com.example.backend.servicedesk.request.web.ReplyRequest"]
    response: Schemas["com.example.backend.servicedesk.request.web.ActivityResponse"]
  }
  "GET /api/requests/{key}/reply-templates": {
    path: {
      key: string
    }
    query: never
    body: never
    response: (Schemas["com.example.backend.servicedesk.replytemplate.web.ReplyTemplateController.TemplateResponse"])[]
  }
  "POST /api/requests/{key}/resolve": {
    path: {
      key: string
    }
    query: never
    body: never
    response: Schemas["com.example.backend.servicedesk.request.web.RequestResponse"]
  }
  "GET /api/requests/{key}/satisfaction": {
    path: {
      key: string
    }
    query: never
    body: never
    response: Schemas["com.example.backend.servicedesk.satisfaction.web.SatisfactionBody"]
  }
  "PUT /api/requests/{key}/satisfaction": {
    path: {
      key: string
    }
    query: never
    body: Schemas["com.example.backend.servicedesk.satisfaction.web.RateRequest"]
    response: Schemas["com.example.backend.servicedesk.satisfaction.web.SatisfactionBody"]
  }
  "GET /api/requests/{key}/services": {
    path: {
      key: string
    }
    query: never
    body: never
    response: (Schemas["com.example.backend.itsm.affectedservice.web.AffectedServiceController.LinkedService"])[]
  }
  "PUT /api/requests/{key}/services": {
    path: {
      key: string
    }
    query: never
    body: Schemas["com.example.backend.itsm.affectedservice.web.AffectedServiceController.LinksBody"]
    response: (Schemas["com.example.backend.itsm.affectedservice.web.AffectedServiceController.LinkedService"])[]
  }
  "GET /api/requests/{key}/services/suggested": {
    path: {
      key: string
    }
    query: never
    body: never
    response: (Schemas["com.example.backend.itsm.affectedservice.web.AffectedServiceController.LinkedService"])[]
  }
  "PUT /api/requests/{key}/sharing": {
    path: {
      key: string
    }
    query: never
    body: Schemas["com.example.backend.servicedesk.request.web.RequestController.SharingBody"]
    response: Schemas["com.example.backend.servicedesk.request.web.RequestResponse"]
  }
  "GET /api/requests/{key}/staff-fields": {
    path: {
      key: string
    }
    query: never
    body: never
    response: (Schemas["com.example.backend.servicedesk.stafffield.web.StaffFieldController.AnswerResponse"])[]
  }
  "PUT /api/requests/{key}/staff-fields/{id}": {
    path: {
      key: string
      id: string
    }
    query: never
    body: Schemas["com.example.backend.servicedesk.stafffield.web.StaffFieldController.AnswerBody"]
    response: Schemas["com.example.backend.servicedesk.stafffield.web.StaffFieldController.AnswerResponse"]
  }
  "GET /api/requests/{key}/tasks": {
    path: {
      key: string
    }
    query: never
    body: never
    response: (Schemas["com.example.backend.servicedesk.task.web.TaskController.TaskResponse"])[]
  }
  "POST /api/requests/{key}/tasks": {
    path: {
      key: string
    }
    query: never
    body: Schemas["com.example.backend.servicedesk.task.web.TaskController.NewTaskBody"]
    response: Schemas["com.example.backend.servicedesk.task.web.TaskController.TaskResponse"]
  }
  "PUT /api/requests/{key}/tasks/{id}": {
    path: {
      key: string
      id: string
    }
    query: never
    body: Schemas["com.example.backend.servicedesk.task.web.TaskController.TaskBody"]
    response: Schemas["com.example.backend.servicedesk.task.web.TaskController.TaskResponse"]
  }
  "DELETE /api/requests/{key}/tasks/{id}": {
    path: {
      key: string
      id: string
    }
    query: never
    body: never
    response: never
  }
  "PUT /api/requests/{key}/team": {
    path: {
      key: string
    }
    query: never
    body: Schemas["com.example.backend.servicedesk.request.web.QueueController.TeamRequest"]
    response: Schemas["com.example.backend.servicedesk.request.web.RequestResponse"]
  }
  "POST /api/requests/{key}/transitions": {
    path: {
      key: string
    }
    query: never
    body: Schemas["com.example.backend.servicedesk.request.web.TransitionRequest"]
    response: Schemas["com.example.backend.servicedesk.request.web.RequestResponse"]
  }
  "GET /api/requests/{key}/vendor": {
    path: {
      key: string
    }
    query: never
    body: never
    response: Schemas["com.example.backend.servicedesk.vendor.web.VendorController.TicketResponse"]
  }
  "PUT /api/requests/{key}/vendor": {
    path: {
      key: string
    }
    query: never
    body: Schemas["com.example.backend.servicedesk.vendor.web.VendorController.TicketBody"]
    response: Schemas["com.example.backend.servicedesk.vendor.web.VendorController.TicketResponse"]
  }
  "DELETE /api/requests/{key}/vendor": {
    path: {
      key: string
    }
    query: never
    body: never
    response: never
  }
  "GET /api/requests/{key}/work-logs": {
    path: {
      key: string
    }
    query: never
    body: never
    response: Schemas["com.example.backend.analytics.worklog.web.WorkLogController.RequestLogsResponse"]
  }
  "POST /api/requests/{key}/work-logs": {
    path: {
      key: string
    }
    query: never
    body: Schemas["com.example.backend.analytics.worklog.web.WorkLogController.LogBody"]
    response: Schemas["com.example.backend.analytics.worklog.web.WorkLogController.LogResponse"]
  }
  "GET /api/requests/mine": {
    path: never
    query: never
    body: never
    response: (Schemas["com.example.backend.servicedesk.request.web.RequestResponse"])[]
  }
  "GET /api/service-catalog": {
    path: never
    query: never
    body: never
    response: (Schemas["com.example.backend.configuration.servicecatalog.web.ServiceCatalogController.ServiceResponse"])[]
  }
  "GET /api/service-catalog/{id}/assets": {
    path: {
      id: string
    }
    query: never
    body: never
    response: (Schemas["com.example.backend.configuration.asset.web.ServiceAssetController.SupportingAsset"])[]
  }
  "PUT /api/service-catalog/{id}/assets": {
    path: {
      id: string
    }
    query: never
    body: Schemas["com.example.backend.configuration.asset.web.ServiceAssetController.AssetsBody"]
    response: (Schemas["com.example.backend.configuration.asset.web.ServiceAssetController.SupportingAsset"])[]
  }
  "GET /api/service-catalog/{id}/contracts": {
    path: {
      id: string
    }
    query: never
    body: never
    response: (Schemas["com.example.backend.configuration.contract.web.ContractController.ContractResponse"])[]
  }
  "GET /api/service-catalog/{id}/offering": {
    path: {
      id: string
    }
    query: never
    body: never
    response: Schemas["com.example.backend.configuration.servicecatalog.web.ServiceOfferingController.OfferingResponse"]
  }
  "GET /api/service-catalog/{id}/open-requests": {
    path: {
      id: string
    }
    query: never
    body: never
    response: (Schemas["com.example.backend.itsm.affectedservice.web.AffectedServiceController.AffectedRequest"])[]
  }
  "POST /api/service-catalog/{id}/options": {
    path: {
      id: string
    }
    query: never
    body: Schemas["com.example.backend.configuration.servicecatalog.web.ServiceOfferingController.OptionBody"]
    response: Schemas["com.example.backend.configuration.servicecatalog.web.ServiceOfferingController.OfferingResponse"]
  }
  "PUT /api/service-catalog/{id}/plan-order": {
    path: {
      id: string
    }
    query: never
    body: Schemas["com.example.backend.configuration.servicecatalog.web.ServiceOfferingController.OrderBody"]
    response: Schemas["com.example.backend.configuration.servicecatalog.web.ServiceOfferingController.OfferingResponse"]
  }
  "POST /api/service-catalog/{id}/plans": {
    path: {
      id: string
    }
    query: never
    body: Schemas["com.example.backend.configuration.servicecatalog.web.ServiceOfferingController.PlanBody"]
    response: Schemas["com.example.backend.configuration.servicecatalog.web.ServiceOfferingController.OfferingResponse"]
  }
  "PUT /api/service-catalog/{id}/tier": {
    path: {
      id: string
    }
    query: never
    body: Schemas["com.example.backend.configuration.servicecatalog.web.ServiceCatalogController.TierBody"]
    response: Schemas["com.example.backend.configuration.servicecatalog.web.ServiceCatalogController.ServiceResponse"]
  }
  "GET /api/service-catalog/open-request-counts": {
    path: never
    query: never
    body: never
    response: Record<string, number>
  }
  "PUT /api/service-options/{id}": {
    path: {
      id: string
    }
    query: never
    body: Schemas["com.example.backend.configuration.servicecatalog.web.ServiceOfferingController.OptionBody"]
    response: Schemas["com.example.backend.configuration.servicecatalog.web.ServiceOfferingController.OfferingResponse"]
  }
  "DELETE /api/service-options/{id}": {
    path: {
      id: string
    }
    query: never
    body: never
    response: Schemas["com.example.backend.configuration.servicecatalog.web.ServiceOfferingController.OfferingResponse"]
  }
  "GET /api/service-plans": {
    path: never
    query: never
    body: never
    response: (Schemas["com.example.backend.configuration.servicecatalog.web.ServiceOfferingController.CatalogPlanResponse"])[]
  }
  "PUT /api/service-plans/{id}": {
    path: {
      id: string
    }
    query: never
    body: Schemas["com.example.backend.configuration.servicecatalog.web.ServiceOfferingController.PlanBody"]
    response: Schemas["com.example.backend.configuration.servicecatalog.web.ServiceOfferingController.OfferingResponse"]
  }
  "DELETE /api/service-plans/{id}": {
    path: {
      id: string
    }
    query: never
    body: never
    response: Schemas["com.example.backend.configuration.servicecatalog.web.ServiceOfferingController.OfferingResponse"]
  }
  "GET /api/service-status": {
    path: never
    query: never
    body: never
    response: Schemas["com.example.backend.selfservice.announcement.web.AnnouncementController.StatusPageResponse"]
  }
  "GET /api/services": {
    path: never
    query: never
    body: never
    response: (Schemas["com.example.backend.platform.itservice.web.ItServiceResponse"])[]
  }
  "POST /api/services": {
    path: never
    query: never
    body: Schemas["com.example.backend.platform.itservice.web.ItServiceRequest"]
    response: Schemas["com.example.backend.platform.itservice.web.ItServiceResponse"]
  }
  "POST /api/services/{itServiceKey}/requests": {
    path: {
      itServiceKey: string
    }
    query: never
    body: Schemas["com.example.backend.servicedesk.request.web.SubmitRequestRequest"]
    response: Schemas["com.example.backend.servicedesk.request.web.RequestResponse"]
  }
  "POST /api/services/{itServiceKey}/requests/on-behalf": {
    path: {
      itServiceKey: string
    }
    query: never
    body: Schemas["com.example.backend.servicedesk.onbehalf.web.BehalfRequestController.BehalfBody"]
    response: Schemas["com.example.backend.servicedesk.onbehalf.web.BehalfRequestController.Created"]
  }
  "GET /api/services/{key}": {
    path: {
      key: string
    }
    query: never
    body: never
    response: Schemas["com.example.backend.platform.itservice.web.ItServiceResponse"]
  }
  "PUT /api/services/{key}": {
    path: {
      key: string
    }
    query: never
    body: Schemas["com.example.backend.platform.itservice.web.ItServiceDetailsRequest"]
    response: Schemas["com.example.backend.platform.itservice.web.ItServiceResponse"]
  }
  "GET /api/services/{key}/alert-integrations": {
    path: {
      key: string
    }
    query: never
    body: never
    response: (Schemas["com.example.backend.alerting.alert.web.AlertIntegrationController.IntegrationResponse"])[]
  }
  "POST /api/services/{key}/alert-integrations": {
    path: {
      key: string
    }
    query: never
    body: Schemas["com.example.backend.alerting.alert.web.AlertIntegrationController.IntegrationBody"]
    response: Schemas["com.example.backend.alerting.alert.web.AlertIntegrationController.CreatedResponse"]
  }
  "DELETE /api/services/{key}/alert-integrations/{id}": {
    path: {
      key: string
      id: string
    }
    query: never
    body: never
    response: never
  }
  "GET /api/services/{key}/alerts": {
    path: {
      key: string
    }
    query: {
      status?: "OPEN" | "ACKNOWLEDGED" | "CLOSED"
    }
    body: never
    response: (Schemas["com.example.backend.alerting.alert.web.AlertController.AlertResponse"])[]
  }
  "GET /api/services/{key}/articles": {
    path: {
      key: string
    }
    query: {
      q?: string
    }
    body: never
    response: (Schemas["com.example.backend.selfservice.knowledge.web.ArticleResponse"])[]
  }
  "POST /api/services/{key}/articles": {
    path: {
      key: string
    }
    query: never
    body: Schemas["com.example.backend.selfservice.knowledge.web.ArticleRequest"]
    response: Schemas["com.example.backend.selfservice.knowledge.web.ArticleResponse"]
  }
  "GET /api/services/{key}/articles/{id}": {
    path: {
      key: string
      id: string
    }
    query: never
    body: never
    response: Schemas["com.example.backend.selfservice.knowledge.web.ArticleResponse"]
  }
  "PUT /api/services/{key}/articles/{id}": {
    path: {
      key: string
      id: string
    }
    query: never
    body: Schemas["com.example.backend.selfservice.knowledge.web.ArticleRequest"]
    response: Schemas["com.example.backend.selfservice.knowledge.web.ArticleResponse"]
  }
  "DELETE /api/services/{key}/articles/{id}": {
    path: {
      key: string
      id: string
    }
    query: never
    body: never
    response: never
  }
  "PUT /api/services/{key}/articles/{id}/feedback": {
    path: {
      key: string
      id: string
    }
    query: never
    body: Schemas["com.example.backend.selfservice.knowledge.web.FeedbackRequest"]
    response: never
  }
  "GET /api/services/{key}/articles/{id}/thumbnail": {
    path: {
      key: string
      id: string
    }
    query: never
    body: never
    response: string
  }
  "PUT /api/services/{key}/articles/{id}/thumbnail": {
    path: {
      key: string
      id: string
    }
    query: never
    body: never
    response: Schemas["com.example.backend.selfservice.knowledge.web.ArticleResponse"]
  }
  "DELETE /api/services/{key}/articles/{id}/thumbnail": {
    path: {
      key: string
      id: string
    }
    query: never
    body: never
    response: Schemas["com.example.backend.selfservice.knowledge.web.ArticleResponse"]
  }
  "GET /api/services/{key}/articles/suggestions": {
    path: {
      key: string
    }
    query: {
      text: string
    }
    body: never
    response: (Schemas["com.example.backend.selfservice.knowledge.web.ArticleResponse"])[]
  }
  "GET /api/services/{key}/automation/rules": {
    path: {
      key: string
    }
    query: never
    body: never
    response: (Schemas["com.example.backend.integration.automation.web.RuleResponse"])[]
  }
  "POST /api/services/{key}/automation/rules": {
    path: {
      key: string
    }
    query: never
    body: Schemas["com.example.backend.integration.automation.web.RuleBody"]
    response: Schemas["com.example.backend.integration.automation.web.RuleResponse"]
  }
  "PUT /api/services/{key}/automation/rules/{id}": {
    path: {
      key: string
      id: string
    }
    query: never
    body: Schemas["com.example.backend.integration.automation.web.RuleBody"]
    response: Schemas["com.example.backend.integration.automation.web.RuleResponse"]
  }
  "DELETE /api/services/{key}/automation/rules/{id}": {
    path: {
      key: string
      id: string
    }
    query: never
    body: never
    response: never
  }
  "GET /api/services/{key}/automation/rules/{id}/runs": {
    path: {
      key: string
      id: string
    }
    query: never
    body: never
    response: (Schemas["com.example.backend.integration.automation.web.RunResponse"])[]
  }
  "GET /api/services/{key}/customer-notices": {
    path: {
      key: string
    }
    query: never
    body: never
    response: (Schemas["com.example.backend.integration.notification.web.CustomerNoticeResponse"])[]
  }
  "PUT /api/services/{key}/customer-notices/{event}": {
    path: {
      key: string
      event: "SUBMITTED" | "REPLIED" | "STATUS_CHANGED"
    }
    query: never
    body: Schemas["com.example.backend.integration.notification.web.CustomerNoticeBody"]
    response: (Schemas["com.example.backend.integration.notification.web.CustomerNoticeResponse"])[]
  }
  "DELETE /api/services/{key}/customer-notices/{event}": {
    path: {
      key: string
      event: "SUBMITTED" | "REPLIED" | "STATUS_CHANGED"
    }
    query: never
    body: never
    response: (Schemas["com.example.backend.integration.notification.web.CustomerNoticeResponse"])[]
  }
  "GET /api/services/{key}/email-channel": {
    path: {
      key: string
    }
    query: never
    body: never
    response: Schemas["com.example.backend.platform.itservice.web.EmailChannelResponse"]
  }
  "PUT /api/services/{key}/email-channel": {
    path: {
      key: string
    }
    query: never
    body: Schemas["com.example.backend.platform.itservice.web.EmailChannelBody"]
    response: Schemas["com.example.backend.platform.itservice.web.EmailChannelResponse"]
  }
  "DELETE /api/services/{key}/email-channel": {
    path: {
      key: string
    }
    query: never
    body: never
    response: never
  }
  "GET /api/services/{key}/files": {
    path: {
      key: string
    }
    query: never
    body: never
    response: (Schemas["com.example.backend.servicedesk.servicefile.web.ServiceFileResponse"])[]
  }
  "POST /api/services/{key}/files": {
    path: {
      key: string
    }
    query: never
    body: Schemas["com.example.backend.servicedesk.servicefile.web.ServiceFileRequest"]
    response: Schemas["com.example.backend.servicedesk.servicefile.web.ServiceFileResponse"]
  }
  "GET /api/services/{key}/files/{id}": {
    path: {
      key: string
      id: string
    }
    query: never
    body: never
    response: string
  }
  "DELETE /api/services/{key}/files/{id}": {
    path: {
      key: string
      id: string
    }
    query: never
    body: never
    response: never
  }
  "GET /api/services/{key}/files/{id}/preview": {
    path: {
      key: string
      id: string
    }
    query: never
    body: never
    response: string
  }
  "POST /api/services/{key}/past-requests/import": {
    path: {
      key: string
    }
    query: never
    body: Schemas["com.example.backend.servicedesk.requestimport.web.PastRequestImportController.ImportBody"]
    response: Schemas["com.example.backend.servicedesk.requestimport.web.PastRequestImportController.ImportResponse"]
  }
  "POST /api/services/{key}/past-requests/import/check": {
    path: {
      key: string
    }
    query: never
    body: Schemas["com.example.backend.servicedesk.requestimport.web.PastRequestImportController.ImportBody"]
    response: Schemas["com.example.backend.servicedesk.requestimport.web.PastRequestImportController.ImportResponse"]
  }
  "GET /api/services/{key}/plan-slas": {
    path: {
      key: string
    }
    query: never
    body: never
    response: (Schemas["com.example.backend.servicedesk.sla.web.PlanSlaController.EntryResponse"])[]
  }
  "PUT /api/services/{key}/plan-slas/{planId}": {
    path: {
      key: string
      planId: string
    }
    query: never
    body: Schemas["com.example.backend.servicedesk.sla.web.PlanSlaController.SettingsBody"]
    response: Schemas["com.example.backend.servicedesk.sla.web.PlanSlaController.EntryResponse"]
  }
  "PUT /api/services/{key}/portal": {
    path: {
      key: string
    }
    query: never
    body: Schemas["com.example.backend.platform.itservice.web.PortalRequest"]
    response: Schemas["com.example.backend.platform.itservice.web.ItServiceResponse"]
  }
  "GET /api/services/{key}/recurring-works": {
    path: {
      key: string
    }
    query: never
    body: never
    response: (Schemas["com.example.backend.servicedesk.recurringwork.web.RecurringWorkController.RecurringWorkResponse"])[]
  }
  "POST /api/services/{key}/recurring-works": {
    path: {
      key: string
    }
    query: never
    body: Schemas["com.example.backend.servicedesk.recurringwork.web.RecurringWorkController.RecurringWorkBody"]
    response: Schemas["com.example.backend.servicedesk.recurringwork.web.RecurringWorkController.RecurringWorkResponse"]
  }
  "PUT /api/services/{key}/recurring-works/{id}": {
    path: {
      key: string
      id: string
    }
    query: never
    body: Schemas["com.example.backend.servicedesk.recurringwork.web.RecurringWorkController.RecurringWorkBody"]
    response: Schemas["com.example.backend.servicedesk.recurringwork.web.RecurringWorkController.RecurringWorkResponse"]
  }
  "DELETE /api/services/{key}/recurring-works/{id}": {
    path: {
      key: string
      id: string
    }
    query: never
    body: never
    response: never
  }
  "GET /api/services/{key}/reply-templates": {
    path: {
      key: string
    }
    query: never
    body: never
    response: (Schemas["com.example.backend.servicedesk.replytemplate.web.ReplyTemplateController.TemplateResponse"])[]
  }
  "POST /api/services/{key}/reply-templates": {
    path: {
      key: string
    }
    query: never
    body: Schemas["com.example.backend.servicedesk.replytemplate.web.ReplyTemplateController.TemplateBody"]
    response: Schemas["com.example.backend.servicedesk.replytemplate.web.ReplyTemplateController.TemplateResponse"]
  }
  "PUT /api/services/{key}/reply-templates/{id}": {
    path: {
      key: string
      id: string
    }
    query: never
    body: Schemas["com.example.backend.servicedesk.replytemplate.web.ReplyTemplateController.TemplateBody"]
    response: Schemas["com.example.backend.servicedesk.replytemplate.web.ReplyTemplateController.TemplateResponse"]
  }
  "DELETE /api/services/{key}/reply-templates/{id}": {
    path: {
      key: string
      id: string
    }
    query: never
    body: never
    response: never
  }
  "GET /api/services/{key}/report": {
    path: {
      key: string
    }
    query: {
      days?: number | null
      from?: string | null
      to?: string | null
    }
    body: never
    response: Schemas["com.example.backend.analytics.report.web.ReportResponse"]
  }
  "GET /api/services/{key}/report/export": {
    path: {
      key: string
    }
    query: {
      days?: number | null
      from?: string | null
      to?: string | null
    }
    body: never
    response: string
  }
  "GET /api/services/{key}/request-types": {
    path: {
      key: string
    }
    query: never
    body: never
    response: (Schemas["com.example.backend.platform.itservice.web.RequestTypeResponse"])[]
  }
  "POST /api/services/{key}/request-types": {
    path: {
      key: string
    }
    query: never
    body: Schemas["com.example.backend.platform.itservice.web.RequestTypeRequest"]
    response: Schemas["com.example.backend.platform.itservice.web.RequestTypeResponse"]
  }
  "GET /api/services/{key}/request-types/{id}": {
    path: {
      key: string
      id: string
    }
    query: never
    body: never
    response: Schemas["com.example.backend.platform.itservice.web.RequestTypeResponse"]
  }
  "PUT /api/services/{key}/request-types/{id}": {
    path: {
      key: string
      id: string
    }
    query: never
    body: Schemas["com.example.backend.platform.itservice.web.RequestTypeRequest"]
    response: Schemas["com.example.backend.platform.itservice.web.RequestTypeResponse"]
  }
  "DELETE /api/services/{key}/request-types/{id}": {
    path: {
      key: string
      id: string
    }
    query: never
    body: never
    response: never
  }
  "GET /api/services/{key}/request-types/{typeId}/option": {
    path: {
      key: string
      typeId: string
    }
    query: never
    body: never
    response: Schemas["com.example.backend.configuration.contract.web.RequestTypeOptionController.TypeOptionResponse"]
  }
  "PUT /api/services/{key}/request-types/{typeId}/option": {
    path: {
      key: string
      typeId: string
    }
    query: never
    body: Schemas["com.example.backend.configuration.contract.web.RequestTypeOptionController.OptionBody"]
    response: Schemas["com.example.backend.configuration.contract.web.RequestTypeOptionController.TypeOptionResponse"]
  }
  "GET /api/services/{key}/request-types/{typeId}/sla-goals": {
    path: {
      key: string
      typeId: string
    }
    query: never
    body: never
    response: Schemas["com.example.backend.servicedesk.sla.web.GoalsBody"]
  }
  "PUT /api/services/{key}/request-types/{typeId}/sla-goals": {
    path: {
      key: string
      typeId: string
    }
    query: never
    body: Schemas["com.example.backend.servicedesk.sla.web.GoalsBody"]
    response: Schemas["com.example.backend.servicedesk.sla.web.GoalsBody"]
  }
  "GET /api/services/{key}/request-types/{typeId}/tasks": {
    path: {
      key: string
      typeId: string
    }
    query: never
    body: never
    response: (Schemas["com.example.backend.servicedesk.task.web.TaskTemplateController.TemplateResponse"])[]
  }
  "PUT /api/services/{key}/request-types/{typeId}/tasks": {
    path: {
      key: string
      typeId: string
    }
    query: never
    body: Schemas["com.example.backend.servicedesk.task.web.TaskTemplateController.TemplatesBody"]
    response: (Schemas["com.example.backend.servicedesk.task.web.TaskTemplateController.TemplateResponse"])[]
  }
  "GET /api/services/{key}/sharing-targets": {
    path: {
      key: string
    }
    query: never
    body: never
    response: (Schemas["com.example.backend.platform.organization.domain.CustomerScope"])[]
  }
  "GET /api/services/{key}/sla-metrics": {
    path: {
      key: string
    }
    query: never
    body: never
    response: Schemas["com.example.backend.servicedesk.sla.web.SlaMetricController.MetricsBody"]
  }
  "PUT /api/services/{key}/sla-metrics": {
    path: {
      key: string
    }
    query: never
    body: Schemas["com.example.backend.servicedesk.sla.web.SlaMetricController.MetricsBody"]
    response: Schemas["com.example.backend.servicedesk.sla.web.SlaMetricController.MetricsBody"]
  }
  "GET /api/services/{key}/staff-fields": {
    path: {
      key: string
    }
    query: never
    body: never
    response: (Schemas["com.example.backend.servicedesk.stafffield.web.StaffFieldController.FieldResponse"])[]
  }
  "PUT /api/services/{key}/staff-fields": {
    path: {
      key: string
    }
    query: never
    body: Schemas["com.example.backend.servicedesk.stafffield.web.StaffFieldController.FieldsBody"]
    response: (Schemas["com.example.backend.servicedesk.stafffield.web.StaffFieldController.FieldResponse"])[]
  }
  "GET /api/services/{key}/teams": {
    path: {
      key: string
    }
    query: never
    body: never
    response: (Schemas["com.example.backend.platform.team.web.TeamController.TeamResponse"])[]
  }
  "GET /api/services/{key}/webhooks": {
    path: {
      key: string
    }
    query: never
    body: never
    response: (Schemas["com.example.backend.platform.itservice.web.WebhookController.WebhookResponse"])[]
  }
  "POST /api/services/{key}/webhooks": {
    path: {
      key: string
    }
    query: never
    body: Schemas["com.example.backend.platform.itservice.web.WebhookController.WebhookBody"]
    response: Schemas["com.example.backend.platform.itservice.web.WebhookController.CreatedResponse"]
  }
  "DELETE /api/services/{key}/webhooks/{id}": {
    path: {
      key: string
      id: string
    }
    query: never
    body: never
    response: never
  }
  "GET /api/services/{key}/work-report": {
    path: {
      key: string
    }
    query: {
      from: string
      to: string
    }
    body: never
    response: Schemas["com.example.backend.analytics.worklog.web.WorkLogController.ReportResponse"]
  }
  "GET /api/services/{key}/workflow": {
    path: {
      key: string
    }
    query: never
    body: never
    response: Schemas["com.example.backend.platform.workflow.web.WorkflowBody"]
  }
  "PUT /api/services/{key}/workflow": {
    path: {
      key: string
    }
    query: never
    body: Schemas["com.example.backend.platform.workflow.web.WorkflowBody"]
    response: Schemas["com.example.backend.platform.workflow.web.WorkflowBody"]
  }
  "PUT /api/settings/assistant": {
    path: never
    query: never
    body: Schemas["com.example.backend.integration.assistant.web.AssistantController.Setting"]
    response: Schemas["com.example.backend.integration.assistant.application.AssistantStatus"]
  }
  "PUT /api/settings/branding": {
    path: never
    query: never
    body: Schemas["com.example.backend.platform.branding.web.BrandingController.NameBody"]
    response: Schemas["com.example.backend.platform.branding.web.BrandingController.BrandingResponse"]
  }
  "PUT /api/settings/branding/color": {
    path: never
    query: never
    body: Schemas["com.example.backend.platform.branding.web.BrandingController.ColorBody"]
    response: Schemas["com.example.backend.platform.branding.web.BrandingController.BrandingResponse"]
  }
  "PUT /api/settings/branding/logo": {
    path: never
    query: never
    body: never
    response: Schemas["com.example.backend.platform.branding.web.BrandingController.BrandingResponse"]
  }
  "DELETE /api/settings/branding/logo": {
    path: never
    query: never
    body: never
    response: Schemas["com.example.backend.platform.branding.web.BrandingController.BrandingResponse"]
  }
  "GET /api/settings/retention": {
    path: never
    query: never
    body: never
    response: Schemas["com.example.backend.servicedesk.retention.web.RetentionController.RetentionResponse"]
  }
  "PUT /api/settings/retention": {
    path: never
    query: never
    body: Schemas["com.example.backend.servicedesk.retention.web.RetentionController.PolicyBody"]
    response: Schemas["com.example.backend.servicedesk.retention.web.RetentionController.RetentionResponse"]
  }
  "DELETE /api/settings/retention": {
    path: never
    query: never
    body: never
    response: never
  }
  "POST /api/settings/retention/preview": {
    path: never
    query: never
    body: Schemas["com.example.backend.servicedesk.retention.web.RetentionController.PolicyBody"]
    response: Schemas["com.example.backend.servicedesk.retention.domain.PurgeCounts"]
  }
  "PUT /api/settings/sign-up": {
    path: never
    query: never
    body: Schemas["com.example.backend.platform.identity.web.SignUpController.SignUpPolicy"]
    response: Schemas["com.example.backend.platform.identity.web.SignUpController.SignUpPolicy"]
  }
  "GET /api/sign-up": {
    path: never
    query: never
    body: never
    response: Schemas["com.example.backend.platform.identity.web.SignUpController.SignUpPolicy"]
  }
  "POST /api/sign-up": {
    path: never
    query: never
    body: Schemas["com.example.backend.platform.identity.web.SignUpController.SignUpBody"]
    response: never
  }
  "GET /api/sla": {
    path: never
    query: {
      requests: (string)[]
    }
    body: never
    response: (Schemas["com.example.backend.servicedesk.request.web.SlaResponse"])[]
  }
  "GET /api/staff": {
    path: never
    query: never
    body: never
    response: (Schemas["com.example.backend.platform.identity.web.UserResponse"])[]
  }
  "GET /api/tasks": {
    path: never
    query: {
      view: "MINE" | "TEAMS" | "DONE"
    }
    body: never
    response: (Schemas["com.example.backend.servicedesk.task.web.TaskController.EntryResponse"])[]
  }
  "PUT /api/teams/{id}": {
    path: {
      id: string
    }
    query: never
    body: Schemas["com.example.backend.platform.team.web.TeamController.TeamBody"]
    response: Schemas["com.example.backend.platform.team.web.TeamController.TeamResponse"]
  }
  "DELETE /api/teams/{id}": {
    path: {
      id: string
    }
    query: never
    body: never
    response: never
  }
  "GET /api/updates": {
    path: never
    query: never
    body: never
    response: Schemas["org.springframework.web.servlet.mvc.method.annotation.SseEmitter"]
  }
  "GET /api/users": {
    path: never
    query: {
      q?: string
      role?: "CUSTOMER" | "AGENT" | "ADMIN" | null
    }
    body: never
    response: (Schemas["com.example.backend.platform.identity.web.AccountResponse"])[]
  }
  "POST /api/users": {
    path: never
    query: never
    body: Schemas["com.example.backend.platform.identity.web.InvitationBody"]
    response: Schemas["com.example.backend.platform.identity.web.InvitationResponse"]
  }
  "PUT /api/users/{id}": {
    path: {
      id: string
    }
    query: never
    body: Schemas["com.example.backend.platform.identity.web.UserUpdateBody"]
    response: Schemas["com.example.backend.platform.identity.web.AccountResponse"]
  }
  "POST /api/users/{id}/invitation": {
    path: {
      id: string
    }
    query: never
    body: never
    response: Schemas["com.example.backend.platform.identity.web.InvitationResponse"]
  }
  "GET /api/vendors": {
    path: never
    query: never
    body: never
    response: (Schemas["com.example.backend.servicedesk.vendor.web.VendorController.VendorResponse"])[]
  }
  "POST /api/vendors": {
    path: never
    query: never
    body: Schemas["com.example.backend.servicedesk.vendor.web.VendorController.VendorBody"]
    response: Schemas["com.example.backend.servicedesk.vendor.web.VendorController.VendorResponse"]
  }
  "PUT /api/vendors/{id}": {
    path: {
      id: string
    }
    query: never
    body: Schemas["com.example.backend.servicedesk.vendor.web.VendorController.VendorBody"]
    response: Schemas["com.example.backend.servicedesk.vendor.web.VendorController.VendorResponse"]
  }
  "DELETE /api/vendors/{id}": {
    path: {
      id: string
    }
    query: never
    body: never
    response: never
  }
  "POST /api/webhooks/{secret}": {
    path: {
      secret: string
    }
    query: never
    body: Schemas["com.example.backend.integration.intake.web.WebhookIntakeController.SubmissionBody"]
    response: Schemas["com.example.backend.integration.intake.web.WebhookIntakeController.CreatedResponse"]
  }
  "PUT /api/work-logs/{id}": {
    path: {
      id: string
    }
    query: never
    body: Schemas["com.example.backend.analytics.worklog.web.WorkLogController.LogBody"]
    response: Schemas["com.example.backend.analytics.worklog.web.WorkLogController.LogResponse"]
  }
  "DELETE /api/work-logs/{id}": {
    path: {
      id: string
    }
    query: never
    body: never
    response: never
  }
}
