const MAX_MINUTES = 24 * 60

const HOURS_AND_MINUTES = /^(?:(\d+(?:\.\d+)?)\s*(?:h|時間))?\s*(?:(\d+)\s*(?:m|分))?$/

export function parseDuration(text: string): number | null {
  const typed = text.normalize('NFKC').trim().toLowerCase()
  if (/^\d+$/.test(typed)) return withinADay(Number(typed))
  const parts = HOURS_AND_MINUTES.exec(typed)
  if (parts === null) return null
  const [, hours = '0', minutes = '0'] = parts
  return withinADay(Math.round(Number(hours) * 60) + Number(minutes))
}

function withinADay(minutes: number): number | null {
  return minutes >= 1 && minutes <= MAX_MINUTES ? minutes : null
}

export function formatDuration(minutes: number): string {
  /* v8 ignore next -- @preserve */
  if (minutes < 0) return '0分'
  const hours = Math.floor(minutes / 60)
  const rest = minutes % 60
  if (hours === 0) return `${String(rest)}分`
  return rest === 0 ? `${String(hours)}時間` : `${String(hours)}時間${String(rest)}分`
}

export function localDate(at: Date): string {
  const pad = (value: number) => String(value).padStart(2, '0')
  return `${String(at.getFullYear())}-${pad(at.getMonth() + 1)}-${pad(at.getDate())}`
}

const MAX_PERIOD_DAYS = 92
const DAY = 24 * 60 * 60 * 1000

export function monthStart(at: Date): string {
  return localDate(new Date(at.getFullYear(), at.getMonth(), 1))
}

export function periodIsValid(from: string, to: string): boolean {
  const span = (Date.parse(to) - Date.parse(from)) / DAY
  return span >= 0 && span < MAX_PERIOD_DAYS
}
