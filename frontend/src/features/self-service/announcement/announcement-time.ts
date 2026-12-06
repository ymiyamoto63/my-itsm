const shown = new Intl.DateTimeFormat('ja-JP', {
  month: 'numeric',
  day: 'numeric',
  hour: '2-digit',
  minute: '2-digit',
})

function pad(value: number): string {
  return String(value).padStart(2, '0')
}

export function toLocalInput(instant: string): string {
  const date = new Date(instant)
  return `${String(date.getFullYear())}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}T${pad(date.getHours())}:${pad(date.getMinutes())}`
}

export function fromLocalInput(local: string): string {
  return new Date(local).toISOString()
}

export function formatInstant(instant: string): string {
  return shown.format(new Date(instant))
}

export function formatPeriod(startsAt: string, endsAt: string | null): string {
  return `${formatInstant(startsAt)} 〜 ${endsAt === null ? '' : formatInstant(endsAt)}`
}
