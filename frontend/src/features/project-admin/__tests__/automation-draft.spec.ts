import { describe, expect, it } from 'vitest'
import { isComplete, newAction, newRule, toggle, trimmed } from '../automation-draft'

describe('automation rule drafts', () => {
  it('starts with a comment to fill in and is incomplete until named and written', () => {
    const rule = newRule()
    expect(isComplete(rule)).toBe(false)

    rule.name = '受付'
    expect(isComplete(rule)).toBe(false)

    rule.actions = [{ type: 'COMMENT', body: '受け付けました', internal: false }]
    expect(isComplete(rule)).toBe(true)
  })

  it('needs one to five actions and a status for every move', () => {
    const rule = { ...newRule(), name: '受付', actions: [newAction('ASSIGN', '')] }
    expect(isComplete(rule)).toBe(true)
    expect(isComplete({ ...rule, actions: [] })).toBe(false)
    expect(
      isComplete({ ...rule, actions: Array.from({ length: 6 }, () => newAction('ASSIGN', '')) }),
    ).toBe(false)
    expect(isComplete({ ...rule, actions: [newAction('MOVE_TO', '')] })).toBe(false)
    expect(isComplete({ ...rule, actions: [newAction('MOVE_TO', 'resolved')] })).toBe(true)
    expect(isComplete({ ...rule, actions: [newAction('SET_PRIORITY', '')] })).toBe(true)
  })

  it('toggles a condition value in and out', () => {
    expect(toggle(['HIGH'], 'LOW')).toEqual(['HIGH', 'LOW'])
    expect(toggle(['HIGH', 'LOW'], 'HIGH')).toEqual(['LOW'])
  })

  it('trims the name and comment bodies before saving', () => {
    const rule = {
      ...newRule(),
      name: ' 受付 ',
      actions: [
        { type: 'COMMENT' as const, body: ' どうぞ ', internal: true },
        newAction('SET_PRIORITY', ''),
      ],
    }
    expect(trimmed(rule)).toEqual({
      ...rule,
      name: '受付',
      actions: [
        { type: 'COMMENT', body: 'どうぞ', internal: true },
        { type: 'SET_PRIORITY', priority: 'HIGH' },
      ],
    })
  })
})
