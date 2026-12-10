import type { Role } from '@/features/platform/auth'
import type { IconName } from '@/shared/ui/icons'
import { i18n } from './i18n'
import type { EverywhereFeature } from './manual-messages'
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

interface EverywhereEntry {
  feature: EverywhereFeature
  label: string
  icon: IconName
  summary: string
  steps: string[]
}

const everywhereFeatures: { feature: EverywhereFeature; label: () => string; icon: IconName }[] = [
  { feature: 'assistant', label: () => i18n.global.t('assistant.title'), icon: 'sparkles' },
  { feature: 'feedback', label: () => i18n.global.t('manual.feedbackTitle'), icon: 'check' },
  { feature: 'theme', label: () => i18n.global.t('manual.themeTitle'), icon: 'moon' },
]

function stepsAt(key: string) {
  const steps: unknown = i18n.global.tm(key)
  return Array.isArray(steps)
    ? steps.map((step: Parameters<typeof i18n.global.rt>[0]) => i18n.global.rt(step))
    : []
}

export function manualFor(role: Role, query: string): ManualGroup[] {
  const { t } = i18n.global
  const words = wordsOf(query)
  return navigationFor(t, role, { approvals: everyApprovalShown }, 'everywhere')
    .map((group) => ({
      label: group.label,
      items: group.items
        .map(({ route, label, icon }) => ({
          route,
          label,
          icon,
          summary: t(`manual.sections.${route}.summary`),
          steps: stepsAt(`manual.sections.${route}.steps`),
        }))
        .filter((entry) =>
          matches(words, [group.label, entry.label, entry.summary, ...entry.steps]),
        ),
    }))
    .filter((group) => group.items.length > 0)
}

function wordsOf(query: string) {
  return query.trim().toLowerCase().split(/\s+/).filter(Boolean)
}

function matches(words: string[], texts: string[]) {
  const text = texts.join('\n').toLowerCase()
  return words.every((word) => text.includes(word))
}

export function everywhereManual(query: string): EverywhereEntry[] {
  const { t } = i18n.global
  const group = t('manual.everywhereLabel')
  return everywhereFeatures
    .map(({ feature, label, icon }) => ({
      feature,
      label: label(),
      icon,
      summary: t(`manual.everywhere.${feature}.summary`),
      steps: stepsAt(`manual.everywhere.${feature}.steps`),
    }))
    .filter((entry) => matches(wordsOf(query), [group, entry.label, entry.summary, ...entry.steps]))
}
