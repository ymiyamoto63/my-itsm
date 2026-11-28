import type { FieldKind, RequestType, RequestTypeInput, WorkCategory } from '@/features/project'

export interface FieldDraft {
  clientId: string
  id?: string
  label: string
  kind: FieldKind
  required: boolean
  optionsText: string
}

export interface RequestTypeDraft {
  name: string
  description: string
  workCategory: WorkCategory
  fields: FieldDraft[]
}

let nextClientId = 0

function clientId(): string {
  nextClientId += 1
  return `field-${String(nextClientId)}`
}

export function emptyDraft(): RequestTypeDraft {
  return { name: '', description: '', workCategory: 'SERVICE_REQUEST', fields: [] }
}

export function draftFrom(type: RequestType): RequestTypeDraft {
  return {
    name: type.name,
    description: type.description,
    workCategory: type.workCategory,
    fields: type.fields.map((field) => ({
      clientId: clientId(),
      id: field.id,
      label: field.label,
      kind: field.kind,
      required: field.required,
      optionsText: field.options.join('\n'),
    })),
  }
}

export function newField(): FieldDraft {
  return { clientId: clientId(), label: '', kind: 'SHORT_TEXT', required: false, optionsText: '' }
}

export function optionsOf(field: FieldDraft): string[] {
  if (field.kind !== 'SELECT') return []
  return [
    ...new Set(
      field.optionsText
        .split('\n')
        .map((line) => line.trim())
        .filter((line) => line !== ''),
    ),
  ]
}

export function toInput(draft: RequestTypeDraft): RequestTypeInput {
  return {
    name: draft.name.trim(),
    description: draft.description.trim(),
    workCategory: draft.workCategory,
    fields: draft.fields.map((field) => ({
      ...(field.id === undefined ? {} : { id: field.id }),
      label: field.label.trim(),
      kind: field.kind,
      required: field.required,
      options: optionsOf(field),
    })),
  }
}

export function moveField(draft: RequestTypeDraft, index: number, offset: -1 | 1): void {
  const target = index + offset
  const moving = draft.fields[index]
  if (moving === undefined || target < 0 || target >= draft.fields.length) return
  draft.fields.splice(index, 1)
  draft.fields.splice(target, 0, moving)
}

export type DraftProblem = 'nameRequired' | 'labelRequired' | 'optionsRequired'

export function problemsOf(draft: RequestTypeDraft): DraftProblem[] {
  const problems: DraftProblem[] = []
  if (draft.name.trim() === '') problems.push('nameRequired')
  if (draft.fields.some((field) => field.label.trim() === '')) problems.push('labelRequired')
  if (draft.fields.some((field) => field.kind === 'SELECT' && optionsOf(field).length === 0)) {
    problems.push('optionsRequired')
  }
  return problems
}
