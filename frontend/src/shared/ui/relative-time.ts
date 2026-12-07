import { onScopeDispose, ref } from 'vue'

const minute = 60_000
const hour = 60 * minute
const day = 24 * hour
const recentDays = 7

const relative = new Intl.RelativeTimeFormat('ja-JP', { numeric: 'auto' })
const absolute = new Intl.DateTimeFormat('ja-JP', { dateStyle: 'medium', timeStyle: 'short' })
const dateOnly = new Intl.DateTimeFormat('ja-JP', { dateStyle: 'medium' })

export function relativeTime(iso: string, now: number): string {
  const at = new Date(iso).getTime()
  const elapsed = now - at
  if (elapsed < minute) return relative.format(0, 'second')
  if (elapsed < hour) return relative.format(-Math.floor(elapsed / minute), 'minute')
  if (elapsed < day) return relative.format(-Math.floor(elapsed / hour), 'hour')
  if (elapsed < recentDays * day) return relative.format(-Math.floor(elapsed / day), 'day')
  return dateOnly.format(at)
}

export function absoluteTime(iso: string): string {
  return absolute.format(new Date(iso))
}

const now = ref(Date.now())
let watchers = 0
let timer: ReturnType<typeof setInterval> | undefined

export function useNow() {
  watchers += 1
  timer ??= setInterval(() => {
    now.value = Date.now()
  }, minute)
  onScopeDispose(() => {
    watchers -= 1
    if (watchers === 0 && timer !== undefined) {
      clearInterval(timer)
      timer = undefined
    }
  })
  return now
}
