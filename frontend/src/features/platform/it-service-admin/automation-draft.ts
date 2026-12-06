import type { RuleAction, RuleInput, Trigger } from './automation-api'

export const MAX_ACTIONS = 5
export const LONGEST_WAIT_HOURS = 30 * 24
const DEFAULT_WAIT_MINUTES = 24 * 60

export function isTimed(trigger: Trigger): boolean {
  return trigger === 'REQUEST_IDLE' || trigger === 'SLA_NEARLY_BREACHED'
}

export function withTrigger(rule: RuleInput, trigger: Trigger): RuleInput {
  return {
    ...rule,
    trigger,
    waitMinutes: isTimed(trigger) ? (rule.waitMinutes ?? DEFAULT_WAIT_MINUTES) : null,
  }
}

export function minutesOf(hours: string): number | null {
  const parsed = Number(hours)
  return hours.trim() === '' || !Number.isFinite(parsed) ? null : Math.round(parsed * 60)
}

export function hoursOf(minutes: number | null): string {
  return minutes === null ? '' : String(Math.round((minutes / 60) * 100) / 100)
}

function waitIsValid(rule: RuleInput): boolean {
  if (!isTimed(rule.trigger)) return rule.waitMinutes === null
  return (
    rule.waitMinutes !== null &&
    rule.waitMinutes >= 1 &&
    rule.waitMinutes <= LONGEST_WAIT_HOURS * 60
  )
}

export const actionTypes = [
  'ASSIGN',
  'SET_PRIORITY',
  'MOVE_TO',
  'ADD_LABEL',
  'REMOVE_LABEL',
  'HAND_OVER',
  'COMMENT',
  'NOTIFY',
  'WEBHOOK',
  'CHAT',
] as const
export type ActionType = (typeof actionTypes)[number]

export function newRule(): RuleInput {
  return {
    name: '',
    enabled: true,
    trigger: 'REQUEST_CREATED',
    waitMinutes: null,
    conditions: {
      requestTypes: [],
      priorities: [],
      statuses: [],
      workCategories: [],
      labels: [],
      assignee: 'ANY',
    },
    actions: [newAction('COMMENT', '')],
  }
}

export function newAction(type: ActionType, firstStatus: string): RuleAction {
  switch (type) {
    case 'ASSIGN':
      return { type, assignee: null }
    case 'SET_PRIORITY':
      return { type, priority: 'HIGH' }
    case 'MOVE_TO':
      return { type, status: firstStatus }
    case 'ADD_LABEL':
    case 'REMOVE_LABEL':
      return { type, label: '' }
    case 'HAND_OVER':
      return { type, team: '' }
    case 'COMMENT':
      return { type, body: '', internal: false }
    case 'NOTIFY':
      return { type, recipient: 'ASSIGNEE', address: null, subject: '', body: '' }
    case 'WEBHOOK':
      return { type, url: '' }
    case 'CHAT':
      return { type, service: 'SLACK', url: '', message: '' }
  }
}

export function labelsOf(text: string): string[] {
  return [...new Set(text.split(/\s+/).filter((label) => label !== ''))]
}

export function toggle<T>(values: readonly T[], value: T): T[] {
  return values.includes(value) ? values.filter((other) => other !== value) : [...values, value]
}

export function isComplete(rule: RuleInput): boolean {
  return (
    rule.name.trim() !== '' &&
    waitIsValid(rule) &&
    rule.actions.length > 0 &&
    rule.actions.length <= MAX_ACTIONS &&
    rule.actions.every((action) => {
      switch (action.type) {
        case 'MOVE_TO':
          return action.status !== ''
        case 'ADD_LABEL':
        case 'REMOVE_LABEL':
          return /^\S{1,50}$/.test(action.label.trim())
        case 'HAND_OVER':
          return action.team !== ''
        case 'COMMENT':
          return action.body.trim() !== ''
        case 'NOTIFY':
          return (
            action.subject.trim() !== '' &&
            action.body.trim() !== '' &&
            (action.recipient !== 'ADDRESS' ||
              /^[^@\s]+@[^@\s]+$/.test(action.address?.trim() ?? ''))
          )
        case 'WEBHOOK':
          return /^https?:\/\/\S+$/.test(action.url.trim())
        case 'CHAT':
          return /^https?:\/\/\S+$/.test(action.url.trim()) && action.message.trim() !== ''
        case 'ASSIGN':
        case 'SET_PRIORITY':
          return true
      }
    })
  )
}

export function trimmed(rule: RuleInput): RuleInput {
  return {
    name: rule.name.trim(),
    enabled: rule.enabled,
    trigger: rule.trigger,
    waitMinutes: rule.waitMinutes,
    conditions: rule.conditions,
    actions: rule.actions.map(trimmedAction),
  }
}

function trimmedAction(action: RuleAction): RuleAction {
  switch (action.type) {
    case 'ADD_LABEL':
    case 'REMOVE_LABEL':
      return { ...action, label: action.label.trim() }
    case 'COMMENT':
      return { ...action, body: action.body.trim() }
    case 'NOTIFY':
      return {
        ...action,
        address: action.recipient === 'ADDRESS' ? (action.address?.trim() ?? '') : null,
        subject: action.subject.trim(),
        body: action.body.trim(),
      }
    case 'WEBHOOK':
      return { ...action, url: action.url.trim() }
    case 'CHAT':
      return { ...action, url: action.url.trim(), message: action.message.trim() }
    case 'ASSIGN':
    case 'SET_PRIORITY':
    case 'MOVE_TO':
    case 'HAND_OVER':
      return action
  }
}
