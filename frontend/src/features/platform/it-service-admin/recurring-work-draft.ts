import type { Priority } from '@/features/service-desk/request'
import type { RecurringWork, RecurringWorkBody } from './recurring-work-api'

export interface RecurringWorkDraft {
  requestTypeId: string
  summary: string
  details: string
  reporterId: string
  priority: Priority
  frequency: RecurringWork['frequency']
  weekday: NonNullable<RecurringWork['weekday']>
  monthDay: number
  intervalMonths: number
  time: string
  startsOn: string
  endsOn: string
  holidayPolicy: RecurringWork['holidayPolicy']
  enabled: boolean
}

export function emptyDraft(today: string): RecurringWorkDraft {
  return {
    requestTypeId: '',
    summary: '',
    details: '',
    reporterId: '',
    priority: 'MEDIUM',
    frequency: 'MONTHLY',
    weekday: 'MONDAY',
    monthDay: 1,
    intervalMonths: 1,
    time: '09:00',
    startsOn: today,
    endsOn: '',
    holidayPolicy: 'AFTER',
    enabled: true,
  }
}

export function draftOf(work: RecurringWork): RecurringWorkDraft {
  return {
    requestTypeId: work.requestTypeId,
    summary: work.summary,
    details: work.details,
    reporterId: work.reporter.id,
    priority: work.priority,
    frequency: work.frequency,
    weekday: work.weekday ?? 'MONDAY',
    monthDay: work.monthDay ?? 1,
    intervalMonths: work.intervalMonths,
    time: work.time.slice(0, 5),
    startsOn: work.startsOn,
    endsOn: work.endsOn ?? '',
    holidayPolicy: work.holidayPolicy,
    enabled: work.enabled,
  }
}

export function bodyOf(draft: RecurringWorkDraft): RecurringWorkBody {
  const monthly = draft.frequency === 'MONTHLY'
  return {
    requestTypeId: draft.requestTypeId,
    summary: draft.summary.trim(),
    details: draft.details,
    reporterId: draft.reporterId,
    priority: draft.priority,
    frequency: draft.frequency,
    weekday: draft.frequency === 'WEEKLY' ? draft.weekday : null,
    monthDay: monthly ? draft.monthDay : null,
    intervalMonths: monthly ? draft.intervalMonths : 1,
    time: draft.time,
    startsOn: draft.startsOn,
    endsOn: draft.endsOn === '' ? null : draft.endsOn,
    holidayPolicy: draft.holidayPolicy,
    enabled: draft.enabled,
  }
}
