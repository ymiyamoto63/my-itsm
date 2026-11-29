import type { SettingChange } from './api'

type Translate = (key: string, named?: Record<string, unknown>) => string

const translatedValues: Record<string, (value: string, t: Translate) => string> = {
  role: (value, t) => t(`role.${value}`),
  active: (value, t) => t(`auditLog.values.active.${value}`),
  customerSignUp: (value, t) => t(`auditLog.values.customerSignUp.${value}`),
  color: (value, t) => t(`projectAdmin.portal.colors.${value}`),
  workCategory: (value, t) => t(`request.workCategory.${value}`),
  holidays: (value, t) => t('auditLog.values.holidays', { count: value }),
}

export function describeValue(field: string, value: string, t: Translate): string {
  if (value === '') return t('auditLog.values.none')
  const translate = translatedValues[field]
  return translate === undefined ? value : translate(value, t)
}

export function describeChange(change: SettingChange, t: Translate) {
  return {
    field: t(`auditLog.fields.${change.field}`),
    before: change.before === '' ? null : describeValue(change.field, change.before, t),
    after: describeValue(change.field, change.after, t),
  }
}
