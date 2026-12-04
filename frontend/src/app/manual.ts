import type { Role } from '@/features/platform/auth'
import type { IconName } from '@/shared/ui/icons'
import { i18n } from './i18n'
import { navigationFor, type NavRoute } from './navigation'

interface ManualEntry {
  route: NavRoute
  label: string
  icon: IconName
  summary: string
  steps: string[]
}

interface ManualGroup {
  label: string
  items: ManualEntry[]
}

const everyApprovalShown = 1

function stepsOf(route: NavRoute) {
  const steps: unknown = i18n.global.tm(`manual.sections.${route}.steps`)
  return Array.isArray(steps)
    ? steps.map((step: Parameters<typeof i18n.global.rt>[0]) => i18n.global.rt(step))
    : []
}

export function manualFor(role: Role, query: string): ManualGroup[] {
  const { t } = i18n.global
  const words = query.trim().toLowerCase().split(/\s+/).filter(Boolean)
  return navigationFor(t, role, everyApprovalShown)
    .map((group) => ({
      label: group.label,
      items: group.items
        .map(({ route, label, icon }) => ({
          route,
          label,
          icon,
          summary: t(`manual.sections.${route}.summary`),
          steps: stepsOf(route),
        }))
        .filter((entry) => {
          const text = [group.label, entry.label, entry.summary, ...entry.steps]
            .join('\n')
            .toLowerCase()
          return words.every((word) => text.includes(word))
        }),
    }))
    .filter((group) => group.items.length > 0)
}
