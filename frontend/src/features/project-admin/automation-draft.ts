import type { RuleAction, RuleInput } from './automation-api'

export const MAX_ACTIONS = 5

export const actionTypes = ['ASSIGN', 'SET_PRIORITY', 'MOVE_TO', 'COMMENT'] as const
export type ActionType = (typeof actionTypes)[number]

export function newRule(): RuleInput {
  return {
    name: '',
    enabled: true,
    trigger: 'REQUEST_CREATED',
    conditions: { requestTypes: [], priorities: [], statuses: [] },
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
    case 'COMMENT':
      return { type, body: '', internal: false }
  }
}

export function toggle<T>(values: readonly T[], value: T): T[] {
  return values.includes(value) ? values.filter((other) => other !== value) : [...values, value]
}

export function isComplete(rule: RuleInput): boolean {
  return (
    rule.name.trim() !== '' &&
    rule.actions.length > 0 &&
    rule.actions.length <= MAX_ACTIONS &&
    rule.actions.every((action) => {
      switch (action.type) {
        case 'MOVE_TO':
          return action.status !== ''
        case 'COMMENT':
          return action.body.trim() !== ''
        case 'ASSIGN':
        case 'SET_PRIORITY':
          return true
      }
    })
  )
}

export function trimmed(rule: RuleInput): RuleInput {
  return {
    ...rule,
    name: rule.name.trim(),
    actions: rule.actions.map((action) =>
      action.type === 'COMMENT' ? { ...action, body: action.body.trim() } : action,
    ),
  }
}
