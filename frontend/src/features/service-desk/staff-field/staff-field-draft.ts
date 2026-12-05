import { hasOptions, type FieldKind } from '@/features/platform/support-desk'
import type { StaffField, StaffFieldBody } from './api'

export interface StaffFieldDraft {
  clientId: string
  id?: string
  label: string
  kind: FieldKind
  optionsText: string
}

let nextClientId = 0

function clientId(): string {
  nextClientId += 1
  return `staff-field-${String(nextClientId)}`
}

export function draftsFrom(fields: StaffField[]): StaffFieldDraft[] {
  return fields.map((field) => ({
    clientId: clientId(),
    id: field.id,
    label: field.label,
    kind: field.kind,
    optionsText: field.options.join('\n'),
  }))
}

export function newDraft(): StaffFieldDraft {
  return { clientId: clientId(), label: '', kind: 'SHORT_TEXT', optionsText: '' }
}

function optionsOf(draft: StaffFieldDraft): string[] {
  if (!hasOptions(draft.kind)) return []
  return [
    ...new Set(
      draft.optionsText
        .split('\n')
        .map((line) => line.trim())
        .filter((line) => line !== ''),
    ),
  ]
}

export function toBodies(drafts: StaffFieldDraft[]): StaffFieldBody[] {
  return drafts.map((draft) => ({
    ...(draft.id === undefined ? {} : { id: draft.id }),
    label: draft.label.trim(),
    kind: draft.kind,
    options: optionsOf(draft),
  }))
}

export type DraftProblem = 'labelRequired' | 'labelDuplicated' | 'optionsRequired'

export function problemsOf(drafts: StaffFieldDraft[]): DraftProblem[] {
  const labels = drafts.map((draft) => draft.label.trim())
  const problems: DraftProblem[] = []
  if (labels.some((label) => label === '')) problems.push('labelRequired')
  if (new Set(labels).size !== labels.length) problems.push('labelDuplicated')
  if (drafts.some((draft) => hasOptions(draft.kind) && optionsOf(draft).length === 0)) {
    problems.push('optionsRequired')
  }
  return problems
}
