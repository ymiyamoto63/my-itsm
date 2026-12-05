import { choicesOf, type FieldKind } from '@/features/platform/support-desk'

const dateTime = new Intl.DateTimeFormat('ja-JP', { dateStyle: 'medium', timeStyle: 'short' })

export function formatDateTime(iso: string): string {
  return dateTime.format(new Date(iso))
}

const date = new Intl.DateTimeFormat('ja-JP', { dateStyle: 'medium' })

export function formatAnswer(kind: FieldKind, value: string, yes: string): string {
  if (kind === 'CHECKBOX') return yes
  if (kind === 'MULTI_SELECT') return choicesOf(value).join('、')
  return kind === 'DATE' ? date.format(new Date(`${value}T00:00:00`)) : value
}
