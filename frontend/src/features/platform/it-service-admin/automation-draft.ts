import type { DelayUnit, RuleAction, RuleInput, Trigger } from './automation-api'

export const MAX_ACTIONS = 5
export const LONGEST_WAIT_HOURS = 30 * 24
export const MOST_BUSINESS_DAYS = 30
const DEFAULT_WAIT_MINUTES = 24 * 60
const DEFAULT_BUSINESS_DAYS = 5

export function isTimed(trigger: Trigger): boolean {
  return (
    trigger === 'REQUEST_IDLE' ||
    trigger === 'STATUS_UNCHANGED' ||
    trigger === 'SLA_NEARLY_BREACHED'
  )
}

export function countsInUnits(trigger: Trigger): boolean {
  return trigger === 'REQUEST_IDLE' || trigger === 'STATUS_UNCHANGED'
}

export function withTrigger(rule: RuleInput, trigger: Trigger): RuleInput {
  if (!isTimed(trigger)) return { ...rule, trigger, delayAmount: null, delayUnit: null }
  if (!countsInUnits(trigger) && rule.delayUnit !== 'MINUTES') {
    return { ...rule, trigger, delayAmount: DEFAULT_WAIT_MINUTES, delayUnit: 'MINUTES' }
  }
  return {
    ...rule,
    trigger,
    delayAmount: rule.delayAmount ?? DEFAULT_WAIT_MINUTES,
    delayUnit: rule.delayUnit ?? 'MINUTES',
  }
}

export function withUnit(rule: RuleInput, unit: DelayUnit): RuleInput {
  if ((unit === 'BUSINESS_DAYS') === (rule.delayUnit === 'BUSINESS_DAYS')) {
    return { ...rule, delayUnit: unit }
  }
  return {
    ...rule,
    delayUnit: unit,
    delayAmount: unit === 'BUSINESS_DAYS' ? DEFAULT_BUSINESS_DAYS : DEFAULT_WAIT_MINUTES,
  }
}

export function amountOf(rule: Pick<RuleInput, 'delayAmount' | 'delayUnit'>): string {
  if (rule.delayAmount === null) return ''
  return rule.delayUnit === 'BUSINESS_DAYS' ? String(rule.delayAmount) : hoursOf(rule.delayAmount)
}

export function withAmount(rule: RuleInput, text: string): RuleInput {
  if (rule.delayUnit !== 'BUSINESS_DAYS') return { ...rule, delayAmount: minutesOf(text) }
  const days = Number(text)
  return { ...rule, delayAmount: text.trim() === '' || !Number.isInteger(days) ? null : days }
}

export function minutesOf(hours: string): number | null {
  const parsed = Number(hours)
  return hours.trim() === '' || !Number.isFinite(parsed) ? null : Math.round(parsed * 60)
}

export function hoursOf(minutes: number | null): string {
  return minutes === null ? '' : String(Math.round((minutes / 60) * 100) / 100)
}

function waitIsValid(rule: RuleInput): boolean {
  if (!isTimed(rule.trigger)) return rule.delayAmount === null && rule.delayUnit === null
  if (rule.delayAmount === null || rule.delayUnit === null || rule.delayAmount < 1) return false
  if (!countsInUnits(rule.trigger) && rule.delayUnit !== 'MINUTES') return false
  return rule.delayUnit === 'BUSINESS_DAYS'
    ? rule.delayAmount <= MOST_BUSINESS_DAYS
    : rule.delayAmount <= LONGEST_WAIT_HOURS * 60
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
    delayAmount: null,
    delayUnit: null,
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
    delayAmount: rule.delayAmount,
    delayUnit: rule.delayUnit,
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
