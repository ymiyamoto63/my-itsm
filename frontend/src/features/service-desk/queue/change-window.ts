const DAY = 24 * 60 * 60 * 1000
export const LONGEST_CHANGE_DAYS = 30
export const SCHEDULE_DAYS = 14

function pad(value: number): string {
  return String(value).padStart(2, '0')
}

export function toLocalInput(iso: string): string {
  const at = new Date(iso)
  return `${String(at.getFullYear())}-${pad(at.getMonth() + 1)}-${pad(at.getDate())}T${pad(at.getHours())}:${pad(at.getMinutes())}`
}

export function fromLocalInput(local: string): string | null {
  if (local === '') return null
  const at = new Date(local)
  return Number.isNaN(at.getTime()) ? null : at.toISOString()
}

export type WindowProblem = 'missing' | 'endsBeforeStart' | 'tooLong'

export function windowProblem(start: string | null, end: string | null): WindowProblem | null {
  if (start === null || end === null) return 'missing'
  const length = Date.parse(end) - Date.parse(start)
  if (length <= 0) return 'endsBeforeStart'
  if (length > LONGEST_CHANGE_DAYS * DAY) return 'tooLong'
  return null
}

export function startOfDay(at: Date): Date {
  return new Date(at.getFullYear(), at.getMonth(), at.getDate())
}

export function addDays(at: Date, days: number): Date {
  return new Date(at.getFullYear(), at.getMonth(), at.getDate() + days)
}

export function scheduleWindow(first: Date): { from: string; to: string } {
  return { from: first.toISOString(), to: addDays(first, SCHEDULE_DAYS).toISOString() }
}

export function dayOf(iso: string, first: Date): Date {
  const day = startOfDay(new Date(iso))
  return day < first ? first : day
}
