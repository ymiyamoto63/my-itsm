import type { Rotation, RotationBody } from './api'

export const MAX_SHIFT_DAYS = 28
export const MAX_MEMBERS = 20
export const MAX_OVERRIDES = 50

export type RotationProblem =
  'noHandoff' | 'shiftDays' | 'noMembers' | 'tooManyMembers' | 'override'

function minutes(local: string) {
  return local.slice(0, 16)
}

export function draftOf(rotation: Rotation | null, nextMorning: string): RotationBody {
  if (rotation === null) {
    return { firstHandoff: nextMorning, shiftDays: 7, memberIds: [], overrides: [] }
  }
  return {
    firstHandoff: minutes(rotation.firstHandoff),
    shiftDays: rotation.shiftDays,
    memberIds: rotation.members.map((member) => member.id),
    overrides: rotation.overrides.map((override) => ({
      userId: override.user.id,
      startsAt: minutes(override.startsAt),
      endsAt: minutes(override.endsAt),
    })),
  }
}

export function problemsOf(draft: RotationBody): RotationProblem[] {
  const problems: RotationProblem[] = []
  if (draft.firstHandoff === '') problems.push('noHandoff')
  if (
    !Number.isInteger(draft.shiftDays) ||
    draft.shiftDays < 1 ||
    draft.shiftDays > MAX_SHIFT_DAYS
  ) {
    problems.push('shiftDays')
  }
  if (draft.memberIds.length === 0) problems.push('noMembers')
  if (draft.memberIds.length > MAX_MEMBERS) problems.push('tooManyMembers')
  if (
    draft.overrides.length > MAX_OVERRIDES ||
    draft.overrides.some(
      (override) =>
        override.userId === '' ||
        override.startsAt === '' ||
        override.endsAt === '' ||
        override.endsAt <= override.startsAt,
    )
  ) {
    problems.push('override')
  }
  return problems
}

export function moved<T>(items: readonly T[], index: number, offset: number): T[] {
  const target = index + offset
  if (target < 0 || target >= items.length) return [...items]
  const result = [...items]
  const [item] = result.splice(index, 1)
  if (item !== undefined) result.splice(target, 0, item)
  return result
}

export function nextMorning(now: Date): string {
  const tomorrow = new Date(now.getFullYear(), now.getMonth(), now.getDate() + 1)
  const pad = (value: number) => String(value).padStart(2, '0')
  return `${String(tomorrow.getFullYear())}-${pad(tomorrow.getMonth() + 1)}-${pad(tomorrow.getDate())}T09:00`
}
