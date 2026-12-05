import { daysOfWeek, type BusinessCalendar, type DayOfWeek } from '@/features/platform/support-desk'

export interface DayDraft {
  day: DayOfWeek
  open: boolean
  start: string
  end: string
}

export interface HolidayDraft {
  clientId: string
  date: string
  name: string
}

export interface BusinessCalendarDraft {
  timeZone: string
  days: DayDraft[]
  holidays: HolidayDraft[]
}

export type CalendarProblem =
  'noWorkingDay' | 'startAfterEnd' | 'holidayIncomplete' | 'holidayDuplicate'

const DEFAULT_START = '09:00'
const DEFAULT_END = '18:00'

let nextClientId = 0

export function newHoliday(): HolidayDraft {
  nextClientId += 1
  return { clientId: `holiday-${String(nextClientId)}`, date: '', name: '' }
}

function minutes(time: string): string {
  return time.slice(0, 5)
}

export function draftFrom(calendar: BusinessCalendar): BusinessCalendarDraft {
  return {
    timeZone: calendar.timeZone,
    days: daysOfWeek.map((day) => {
      const hours = calendar.workingHours.find((hours) => hours.day === day)
      return {
        day,
        open: hours !== undefined,
        start: hours === undefined ? DEFAULT_START : minutes(hours.start),
        end: hours === undefined ? DEFAULT_END : minutes(hours.end),
      }
    }),
    holidays: calendar.holidays.map((holiday) => ({ ...newHoliday(), ...holiday })),
  }
}

export function toInput(draft: BusinessCalendarDraft): BusinessCalendar {
  return {
    timeZone: draft.timeZone,
    workingHours: draft.days
      .filter((day) => day.open)
      .map(({ day, start, end }) => ({ day, start, end })),
    holidays: draft.holidays.map(({ date, name }) => ({ date, name: name.trim() })),
  }
}

export function problemsOf(draft: BusinessCalendarDraft): CalendarProblem[] {
  const problems: CalendarProblem[] = []
  const openDays = draft.days.filter((day) => day.open)
  if (openDays.length === 0) problems.push('noWorkingDay')
  if (openDays.some((day) => day.start === '' || day.end === '' || day.start >= day.end)) {
    problems.push('startAfterEnd')
  }
  if (draft.holidays.some((holiday) => holiday.date === '' || holiday.name.trim() === '')) {
    problems.push('holidayIncomplete')
  }
  const dates = draft.holidays.map((holiday) => holiday.date).filter((date) => date !== '')
  if (new Set(dates).size !== dates.length) problems.push('holidayDuplicate')
  return problems
}

export function timeZonesIncluding(current: string): string[] {
  const zones = Intl.supportedValuesOf('timeZone')
  return zones.includes(current) ? zones : [current, ...zones]
}
