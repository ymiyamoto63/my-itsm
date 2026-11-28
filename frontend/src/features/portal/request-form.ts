import type { FieldKind, RequestType } from '@/features/project'

export interface FormFieldShape {
  key: string
  label: string
  kind: FieldKind
  required: boolean
  options: string[]
}

export interface RequestFormValues {
  summary: string
  details: string
  answers: Record<string, string>
}

export function emptyValues(): RequestFormValues {
  return { summary: '', details: '', answers: {} }
}

export function fieldsOf(type: RequestType): FormFieldShape[] {
  return type.fields.map((field) => ({ ...field, key: field.id }))
}

export const SUMMARY = 'summary'

export function missingOf(fields: FormFieldShape[], values: RequestFormValues): Set<string> {
  const missing = new Set<string>()
  if (values.summary.trim() === '') missing.add(SUMMARY)
  for (const field of fields) {
    if (field.required && (values.answers[field.key] ?? '').trim() === '') missing.add(field.key)
  }
  return missing
}

export function toAnswers(fields: FormFieldShape[], values: RequestFormValues) {
  return Object.fromEntries(
    fields
      .map((field) => [field.key, (values.answers[field.key] ?? '').trim()] as const)
      .filter(([, value]) => value !== ''),
  )
}

const dateTime = new Intl.DateTimeFormat('ja-JP', { dateStyle: 'medium', timeStyle: 'short' })

export function formatDateTime(iso: string): string {
  return dateTime.format(new Date(iso))
}
