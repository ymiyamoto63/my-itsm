import { formatPeriod } from '@/features/self-service/announcement'
import type { SettingChange } from './api'

type Translate = (key: string, named?: Record<string, unknown>) => string

const longestShown = 40
const slaPrefix = 'sla.'

const translatedValues: Record<string, (value: string, t: Translate) => string> = {
  role: (value, t) => t(`role.${value}`),
  active: (value, t) => t(`auditLog.values.active.${value}`),
  enabled: (value, t) => t(`auditLog.values.enabled.${value}`),
  assistantEnabled: (value, t) => t(`auditLog.values.assistantEnabled.${value}`),
  apiTokensRevoked: (value, t) => t(`auditLog.values.apiTokensRevoked.${value}`),
  repliesNeedApproval: (value, t) => t(`auditLog.values.repliesNeedApproval.${value}`),
  color: (value, t) => t(`itServiceAdmin.portal.colors.${value}`),
  icon: (value, t) => t(`itServiceAdmin.portal.icons.${value}`),
  brandColor: (value, t) => t(`branding.color.colors.${value}`),
  workCategory: (value, t) => t(`request.workCategory.${value}`),
  holidays: (value, t) => t('auditLog.values.holidays', { count: value }),
  notice: (value, t) => t(`itServiceAdmin.notices.events.${value}.title`),
  trigger: (value, t) => t(`itServiceAdmin.automation.triggers.${value}`),
  assignment: (value, t) => t(`team.assignments.${value}`),
  body: (value) => shortened(value),
  tone: (value, t) => t(`announcement.tones.${value}`),
  tier: (value, t) => t(`serviceCatalog.tiers.${value}`),
  period: (value) => period(value),
  slaCalendar: (value, t) => t(`itServiceAdmin.planSla.calendars.${value}`),
}

function period(value: string): string {
  const [startsAt = '', endsAt = ''] = value.split(' 〜 ')
  return formatPeriod(startsAt, endsAt === '' ? null : endsAt)
}

function shortened(text: string): string {
  const firstLine = text.split('\n')[0] ?? ''
  const chars = Array.from(firstLine)
  return chars.length > longestShown || firstLine !== text.trimEnd()
    ? `${chars.slice(0, longestShown).join('')}…`
    : firstLine
}

function duration(minutes: string, t: Translate): string {
  const total = Number(minutes)
  return total % 60 === 0
    ? t('auditLog.values.hours', { count: total / 60 })
    : t('auditLog.values.minutes', { count: total })
}

export function describeValue(field: string, value: string, t: Translate): string {
  if (value === '') return t('auditLog.values.none')
  if (field.startsWith(slaPrefix)) return duration(value, t)
  const translate = translatedValues[field]
  return translate === undefined ? value : translate(value, t)
}

function describeField(field: string, t: Translate): string {
  if (!field.startsWith(slaPrefix)) return t(`auditLog.fields.${field}`)
  const goal = field.slice(slaPrefix.length)
  const separator = goal.lastIndexOf('.')
  return t('auditLog.fields.sla', {
    metric: goal.slice(0, separator),
    priority: t(`request.priority.${goal.slice(separator + 1)}`),
  })
}

export function describeChange(change: SettingChange, t: Translate) {
  return {
    field: describeField(change.field, t),
    before: change.before === '' ? null : describeValue(change.field, change.before, t),
    after: describeValue(change.field, change.after, t),
  }
}
