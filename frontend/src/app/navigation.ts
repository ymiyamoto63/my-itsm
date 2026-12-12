import type { Role } from '@/features/platform/auth'
import type { IconName } from '@/shared/ui/icons'

export type NavRoute =
  | 'my-work'
  | 'home'
  | 'my-requests'
  | 'approvals'
  | 'my-contracts'
  | 'my-assets'
  | 'my-report'
  | 'service-status'
  | 'queue'
  | 'tasks'
  | 'major-incidents'
  | 'known-errors'
  | 'alerts'
  | 'on-call'
  | 'change-schedule'
  | 'assets'
  | 'services'
  | 'departments'
  | 'knowledge'
  | 'reply-templates'
  | 'service-files'
  | 'reports'
  | 'customer-reports'
  | 'work-report'
  | 'admin-organizations'
  | 'admin-users'
  | 'admin-branding'
  | 'admin-announcements'
  | 'customer-invitations'
  | 'admin-retention'
  | 'admin-vendors'
  | 'admin-audit-log'
  | 'manual'
  | 'glossary'
  | 'functional-spec'

interface NavItem {
  route: NavRoute
  label: string
  icon: IconName
  badge?: number
  badgeLabel?: string
}

export interface NavGroup {
  label: string
  items: NavItem[]
}

type Audience = 'everyone' | 'customer' | 'staff' | 'steward' | 'admin'

type NavEntry = Omit<NavItem, 'badge' | 'badgeLabel'> & {
  audience: Audience
  inStaffSidebar?: false
}

export interface NavCounts {
  approvals: number
  unassigned?: number
  openAlerts?: number
  managesServices?: boolean
}

export type NavPlace = 'sidebar' | 'everywhere'

type Translate = (key: string, values?: Record<string, unknown>) => string

const groupsOf = (t: Translate): { label: string; entries: NavEntry[] }[] => [
  {
    label: t('nav.groups.mine'),
    entries: [
      { route: 'my-work', label: t('myWork.nav'), icon: 'briefcase', audience: 'staff' },
      { route: 'home', label: t('nav.helpCenter'), icon: 'home', audience: 'everyone' },
      {
        route: 'my-requests',
        label: t('portal.myRequests'),
        icon: 'inbox',
        audience: 'everyone',
        inStaffSidebar: false,
      },
      { route: 'approvals', label: t('portal.approvals.nav'), icon: 'check', audience: 'everyone' },
      {
        route: 'my-contracts',
        label: t('contract.mine.nav'),
        icon: 'scroll',
        audience: 'customer',
      },
      { route: 'my-assets', label: t('asset.mine.nav'), icon: 'box', audience: 'customer' },
      {
        route: 'my-report',
        label: t('report.customer.mine.nav'),
        icon: 'chart',
        audience: 'customer',
      },
      {
        route: 'service-status',
        label: t('announcement.status.nav'),
        icon: 'activity',
        audience: 'everyone',
        inStaffSidebar: false,
      },
    ],
  },
  {
    label: t('nav.groups.serviceDesk'),
    entries: [
      { route: 'queue', label: t('queue.nav'), icon: 'queue', audience: 'staff' },
      { route: 'tasks', label: t('task.nav'), icon: 'list-checks', audience: 'staff' },
      { route: 'major-incidents', label: t('majorIncident.nav'), icon: 'flame', audience: 'staff' },
      {
        route: 'known-errors',
        label: t('problem.knownErrors.nav'),
        icon: 'book',
        audience: 'staff',
      },
      { route: 'alerts', label: t('alert.nav'), icon: 'bell-ring', audience: 'staff' },
      { route: 'on-call', label: t('onCall.nav'), icon: 'phone', audience: 'staff' },
    ],
  },
  {
    label: t('nav.groups.changesAndAssets'),
    entries: [
      {
        route: 'change-schedule',
        label: t('queue.schedule.nav'),
        icon: 'calendar',
        audience: 'staff',
      },
      { route: 'assets', label: t('asset.nav'), icon: 'box', audience: 'staff' },
      { route: 'services', label: t('serviceCatalog.nav'), icon: 'layers', audience: 'staff' },
      { route: 'departments', label: t('department.nav'), icon: 'network', audience: 'staff' },
    ],
  },
  {
    label: t('nav.groups.knowledge'),
    entries: [
      { route: 'knowledge', label: t('knowledge.nav'), icon: 'book', audience: 'staff' },
      {
        route: 'reply-templates',
        label: t('replyTemplate.nav'),
        icon: 'message',
        audience: 'staff',
      },
      {
        route: 'service-files',
        label: t('serviceFile.nav'),
        icon: 'folder',
        audience: 'staff',
      },
    ],
  },
  {
    label: t('nav.groups.insights'),
    entries: [
      { route: 'reports', label: t('report.nav'), icon: 'chart', audience: 'staff' },
      {
        route: 'customer-reports',
        label: t('report.customer.nav'),
        icon: 'scroll',
        audience: 'staff',
      },
      { route: 'work-report', label: t('workLog.nav'), icon: 'clock', audience: 'staff' },
    ],
  },
  {
    label: t('nav.groups.admin'),
    entries: [
      {
        route: 'admin-organizations',
        label: t('organization.nav'),
        icon: 'building',
        audience: 'admin',
      },
      { route: 'admin-users', label: t('userAdmin.nav'), icon: 'users', audience: 'admin' },
      {
        route: 'admin-branding',
        label: t('branding.nav'),
        icon: 'image',
        audience: 'admin',
      },
      {
        route: 'admin-announcements',
        label: t('announcement.nav'),
        icon: 'megaphone',
        audience: 'steward',
      },
      {
        route: 'customer-invitations',
        label: t('organization.invite.nav'),
        icon: 'user',
        audience: 'steward',
      },
      {
        route: 'admin-vendors',
        label: t('vendor.nav'),
        icon: 'briefcase',
        audience: 'admin',
      },
      {
        route: 'admin-retention',
        label: t('retention.nav'),
        icon: 'archive',
        audience: 'admin',
      },
      { route: 'admin-audit-log', label: t('auditLog.nav'), icon: 'scroll', audience: 'admin' },
    ],
  },
  {
    label: t('nav.groups.help'),
    entries: [
      { route: 'manual', label: t('manual.nav'), icon: 'help', audience: 'everyone' },
      { route: 'glossary', label: t('glossary.nav'), icon: 'book-a', audience: 'everyone' },
      {
        route: 'functional-spec',
        label: t('functionalSpec.nav'),
        icon: 'book',
        audience: 'staff',
      },
    ],
  },
]

const audiences: Record<Role, Audience[]> = {
  CUSTOMER: ['everyone', 'customer'],
  AGENT: ['everyone', 'staff'],
  ADMIN: ['everyone', 'staff', 'steward', 'admin'],
}

function badgeOf(
  route: NavRoute,
  counts: NavCounts,
  t: Translate,
): Pick<NavItem, 'badge' | 'badgeLabel'> {
  const labels: Partial<Record<NavRoute, (count: number) => string>> = {
    approvals: (count) => t('nav.badges.approvals', { count }),
    queue: (count) => t('nav.badges.unassigned', { count }),
    alerts: (count) => t('nav.badges.openAlerts', { count }),
  }
  const counted: Partial<Record<NavRoute, number | undefined>> = {
    approvals: counts.approvals,
    queue: counts.unassigned,
    alerts: counts.openAlerts,
  }
  const count = counted[route]
  const label = labels[route]
  return count === undefined || count === 0 || label === undefined
    ? {}
    : { badge: count, badgeLabel: label(count) }
}

export function navigationFor(
  t: Translate,
  role: Role,
  counts: NavCounts,
  place: NavPlace = 'sidebar',
): NavGroup[] {
  const staff = role !== 'CUSTOMER'
  return groupsOf(t)
    .map((group) => ({
      label: group.label,
      items: group.entries
        .filter(
          (entry) =>
            audiences[role].includes(entry.audience) ||
            (entry.audience === 'steward' && counts.managesServices === true),
        )
        .filter((entry) => place === 'everywhere' || !staff || entry.inStaffSidebar !== false)
        .filter((entry) => entry.route !== 'approvals' || staff || counts.approvals > 0)
        .map(({ route, label, icon }): NavItem => ({
          route,
          label,
          icon,
          ...badgeOf(route, counts, t),
        })),
    }))
    .filter((group) => group.items.length > 0)
}
