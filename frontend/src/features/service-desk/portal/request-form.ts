import {
  choicesOf,
  type FieldKind,
  type RequestType,
  type ShownWhen,
} from '@/features/platform/support-desk'

export interface FormFieldShape {
  key: string
  label: string
  kind: FieldKind
  required: boolean
  options: string[]
  shownWhen: ShownWhen | null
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

export function visibleFields(
  fields: FormFieldShape[],
  answers: Record<string, string>,
): FormFieldShape[] {
  const shown: boolean[] = []
  return fields.filter((field, position) => {
    const condition = field.shownWhen
    const controlling = condition === null ? undefined : fields[condition.field]
    shown[position] =
      condition === null ||
      (controlling !== undefined &&
        shown[condition.field] === true &&
        choicesOf(answers[controlling.key] ?? '').includes(condition.option))
    return shown[position]
  })
}

export function missingOf(fields: FormFieldShape[], values: RequestFormValues): Set<string> {
  const missing = new Set<string>()
  if (values.summary.trim() === '') missing.add(SUMMARY)
  for (const field of visibleFields(fields, values.answers)) {
    if (field.required && (values.answers[field.key] ?? '').trim() === '') missing.add(field.key)
  }
  return missing
}

export function toAnswers(fields: FormFieldShape[], values: RequestFormValues) {
  return Object.fromEntries(
    visibleFields(fields, values.answers)
      .map((field) => [field.key, (values.answers[field.key] ?? '').trim()] as const)
      .filter(([, value]) => value !== ''),
  )
}
