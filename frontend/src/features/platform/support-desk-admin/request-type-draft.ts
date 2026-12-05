import {
  hasOptions,
  type FieldKind,
  type RequestType,
  type RequestTypeInput,
  type ShownWhen,
  type WorkCategory,
} from '@/features/platform/support-desk'

export interface FieldDraft {
  clientId: string
  id?: string
  label: string
  kind: FieldKind
  required: boolean
  optionsText: string
  shownWhen: DraftCondition | null
}

export interface DraftCondition {
  clientId: string
  option: string
}

export interface RequestTypeDraft {
  name: string
  description: string
  group: string
  workCategory: WorkCategory
  standardChange: boolean
  fields: FieldDraft[]
}

export const GROUP_LIMIT = 50

let nextClientId = 0

function clientId(): string {
  nextClientId += 1
  return `field-${String(nextClientId)}`
}

export function emptyDraft(): RequestTypeDraft {
  return {
    name: '',
    description: '',
    group: '',
    workCategory: 'SERVICE_REQUEST',
    standardChange: false,
    fields: [],
  }
}

export function draftFrom(type: RequestType): RequestTypeDraft {
  const clientIds = type.fields.map(() => clientId())
  return {
    name: type.name,
    description: type.description,
    group: type.group,
    workCategory: type.workCategory,
    standardChange: type.standardChange,
    fields: type.fields.map((field, position) => ({
      clientId: clientIds[position] ?? clientId(),
      id: field.id,
      label: field.label,
      kind: field.kind,
      required: field.required,
      optionsText: field.options.join('\n'),
      shownWhen:
        field.shownWhen === null
          ? null
          : { clientId: clientIds[field.shownWhen.field] ?? '', option: field.shownWhen.option },
    })),
  }
}

export function newField(): FieldDraft {
  return {
    clientId: clientId(),
    label: '',
    kind: 'SHORT_TEXT',
    required: false,
    optionsText: '',
    shownWhen: null,
  }
}

function optionsOf(field: FieldDraft): string[] {
  if (!hasOptions(field.kind)) return []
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
    group: draft.group.trim(),
    workCategory: draft.workCategory,
    standardChange: draft.workCategory === 'CHANGE' && draft.standardChange,
    fields: draft.fields.map((field) => ({
      ...(field.id === undefined ? {} : { id: field.id }),
      label: field.label.trim(),
      kind: field.kind,
      required: field.required,
      options: optionsOf(field),
      shownWhen: conditionOf(draft, field),
    })),
  }
}

export interface ConditionChoice {
  clientId: string
  label: string
  option: string
}

export function conditionChoices(draft: RequestTypeDraft, index: number): ConditionChoice[] {
  return draft.fields
    .slice(0, index)
    .flatMap((field) =>
      optionsOf(field).map((option) => ({ clientId: field.clientId, label: field.label, option })),
    )
}

function conditionOf(draft: RequestTypeDraft, field: FieldDraft): ShownWhen | null {
  const condition = field.shownWhen
  if (condition === null) return null
  return {
    field: draft.fields.findIndex((other) => other.clientId === condition.clientId),
    option: condition.option,
  }
}

function hasBrokenCondition(draft: RequestTypeDraft, index: number): boolean {
  const condition = draft.fields[index]?.shownWhen ?? null
  return (
    condition !== null &&
    !conditionChoices(draft, index).some(
      (choice) => choice.clientId === condition.clientId && choice.option === condition.option,
    )
  )
}

export function moveField(draft: RequestTypeDraft, index: number, offset: -1 | 1): void {
  const target = index + offset
  const moving = draft.fields[index]
  if (moving === undefined || target < 0 || target >= draft.fields.length) return
  draft.fields.splice(index, 1)
  draft.fields.splice(target, 0, moving)
}

export type DraftProblem = 'nameRequired' | 'labelRequired' | 'optionsRequired' | 'conditionBroken'

export function problemsOf(draft: RequestTypeDraft): DraftProblem[] {
  const problems: DraftProblem[] = []
  if (draft.name.trim() === '') problems.push('nameRequired')
  if (draft.fields.some((field) => field.label.trim() === '')) problems.push('labelRequired')
  if (draft.fields.some((field) => hasOptions(field.kind) && optionsOf(field).length === 0)) {
    problems.push('optionsRequired')
  }
  if (draft.fields.some((_, index) => hasBrokenCondition(draft, index))) {
    problems.push('conditionBroken')
  }
  return problems
}
