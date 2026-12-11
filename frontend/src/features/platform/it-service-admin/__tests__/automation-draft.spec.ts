import { describe, expect, it } from 'vitest'
import {
  amountOf,
  hoursOf,
  isComplete,
  labelsOf,
  minutesOf,
  newAction,
  newRule,
  toggle,
  trimmed,
  withAmount,
  withTrigger,
  withUnit,
} from '../automation-draft'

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

  it('reads labels separated by any spaces once each', () => {
    expect(labelsOf(' VPN  至急\tVPN ')).toEqual(['VPN', '至急'])
    expect(labelsOf('   ')).toEqual([])
  })

  it('needs a label without spaces and a chosen team', () => {
    const rule = { ...newRule(), name: '受付' }
    expect(isComplete({ ...rule, actions: [newAction('ADD_LABEL', '')] })).toBe(false)
    expect(isComplete({ ...rule, actions: [{ type: 'ADD_LABEL', label: ' 至急 ' }] })).toBe(true)
    expect(isComplete({ ...rule, actions: [{ type: 'REMOVE_LABEL', label: '至 急' }] })).toBe(false)
    expect(isComplete({ ...rule, actions: [newAction('HAND_OVER', '')] })).toBe(false)
    expect(isComplete({ ...rule, actions: [{ type: 'HAND_OVER', team: 'team-1' }] })).toBe(true)
    expect(
      trimmed({ ...rule, actions: [{ type: 'REMOVE_LABEL', label: ' 至急 ' }] }).actions,
    ).toEqual([{ type: 'REMOVE_LABEL', label: '至急' }])
  })

  it('sends only what a rule is made of, not the id of the rule being edited', () => {
    const saved = { ...newRule(), id: 'rule-1', name: ' 受付 ' }
    expect(trimmed(saved)).toEqual({ ...newRule(), name: '受付' })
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

  it('waits only for timed triggers, a day unless told otherwise', () => {
    const rule = { ...newRule(), name: '受付', actions: [newAction('ASSIGN', '')] }
    const idle = withTrigger(rule, 'REQUEST_IDLE')
    expect(idle).toMatchObject({ delayAmount: 24 * 60, delayUnit: 'MINUTES' })
    expect(isComplete(idle)).toBe(true)
    expect(withTrigger({ ...idle, delayAmount: 90 }, 'SLA_NEARLY_BREACHED').delayAmount).toBe(90)
    expect(withTrigger(idle, 'STATUS_CHANGED')).toMatchObject({
      delayAmount: null,
      delayUnit: null,
    })
    expect(isComplete({ ...idle, delayAmount: null })).toBe(false)
    expect(isComplete({ ...idle, delayUnit: null })).toBe(false)
    expect(isComplete({ ...idle, delayAmount: 0 })).toBe(false)
    expect(isComplete({ ...idle, delayAmount: 30 * 24 * 60 })).toBe(true)
    expect(isComplete({ ...idle, delayAmount: 30 * 24 * 60 + 1 })).toBe(false)
    expect(isComplete({ ...rule, delayAmount: 60, delayUnit: 'MINUTES' })).toBe(false)
  })

  it('counts in working hours or business days only while a request waits', () => {
    const rule = { ...newRule(), name: '催促', actions: [newAction('ASSIGN', '')] }
    const held = withUnit(withTrigger(rule, 'STATUS_UNCHANGED'), 'BUSINESS_DAYS')
    expect(held).toMatchObject({ delayAmount: 5, delayUnit: 'BUSINESS_DAYS' })
    expect(amountOf(held)).toBe('5')
    expect(isComplete(held)).toBe(true)
    expect(isComplete({ ...held, delayAmount: 30 })).toBe(true)
    expect(isComplete({ ...held, delayAmount: 31 })).toBe(false)
    expect(withAmount(held, '3').delayAmount).toBe(3)
    expect(withAmount(held, '1.5').delayAmount).toBeNull()
    expect(withAmount(held, ' ').delayAmount).toBeNull()

    const working = withUnit(held, 'WORKING_MINUTES')
    expect(working).toMatchObject({ delayAmount: 24 * 60, delayUnit: 'WORKING_MINUTES' })
    expect(withUnit({ ...working, delayAmount: 90 }, 'MINUTES').delayAmount).toBe(90)
    expect(amountOf(withAmount(working, '1.5'))).toBe('1.5')

    const sla = withTrigger(working, 'SLA_NEARLY_BREACHED')
    expect(sla).toMatchObject({ delayAmount: 24 * 60, delayUnit: 'MINUTES' })
    expect(isComplete({ ...sla, delayUnit: 'WORKING_MINUTES' })).toBe(false)
    expect(isComplete({ ...sla, delayUnit: 'BUSINESS_DAYS', delayAmount: 5 })).toBe(false)
    expect(amountOf({ delayAmount: null, delayUnit: null })).toBe('')
  })

  it('converts between hours typed and minutes stored', () => {
    expect(minutesOf('1.5')).toBe(90)
    expect(minutesOf(' ')).toBeNull()
    expect(minutesOf('abc')).toBeNull()
    expect(hoursOf(90)).toBe('1.5')
    expect(hoursOf(100)).toBe('1.67')
    expect(hoursOf(null)).toBe('')
  })

  it('needs a subject, a body and an address for mails, and an http URL for webhooks', () => {
    const rule = { ...newRule(), name: '連絡' }
    const mail = {
      type: 'NOTIFY' as const,
      recipient: 'ADDRESS' as const,
      address: 'team@example.com',
      subject: '件名',
      body: '本文',
    }
    expect(isComplete({ ...rule, actions: [mail] })).toBe(true)
    expect(isComplete({ ...rule, actions: [{ ...mail, address: 'team' }] })).toBe(false)
    expect(isComplete({ ...rule, actions: [{ ...mail, address: null }] })).toBe(false)
    expect(
      isComplete({ ...rule, actions: [{ ...mail, recipient: 'REPORTER', address: null }] }),
    ).toBe(true)
    expect(isComplete({ ...rule, actions: [{ ...mail, subject: ' ' }] })).toBe(false)
    expect(isComplete({ ...rule, actions: [{ ...mail, body: ' ' }] })).toBe(false)
    expect(isComplete({ ...rule, actions: [newAction('NOTIFY', '')] })).toBe(false)
    expect(
      isComplete({ ...rule, actions: [{ type: 'WEBHOOK', url: 'https://hooks.example.com/a' }] }),
    ).toBe(true)
    expect(isComplete({ ...rule, actions: [{ type: 'WEBHOOK', url: 'ftp://example.com' }] })).toBe(
      false,
    )
    expect(isComplete({ ...rule, actions: [newAction('WEBHOOK', '')] })).toBe(false)
  })

  it('needs an http URL and a message for chat messages, and trims them', () => {
    const rule = { ...newRule(), name: '連絡' }
    const chat = {
      type: 'CHAT' as const,
      service: 'TEAMS' as const,
      url: ' https://example.logic.azure.com/workflows/a ',
      message: ' 新しい依頼 ',
    }
    expect(newAction('CHAT', '')).toEqual({ type: 'CHAT', service: 'SLACK', url: '', message: '' })
    expect(isComplete({ ...rule, actions: [chat] })).toBe(true)
    expect(isComplete({ ...rule, actions: [{ ...chat, url: 'hooks.slack.com' }] })).toBe(false)
    expect(isComplete({ ...rule, actions: [{ ...chat, message: ' ' }] })).toBe(false)
    expect(trimmed({ ...rule, actions: [chat] }).actions).toEqual([
      {
        type: 'CHAT',
        service: 'TEAMS',
        url: 'https://example.logic.azure.com/workflows/a',
        message: '新しい依頼',
      },
    ])
  })

  it('trims mails and webhooks and drops the address of mails to people', () => {
    const rule = {
      ...newRule(),
      actions: [
        {
          type: 'NOTIFY' as const,
          recipient: 'ADDRESS' as const,
          address: ' a@example.com ',
          subject: ' 件名 ',
          body: ' 本文 ',
        },
        {
          type: 'NOTIFY' as const,
          recipient: 'REPORTER' as const,
          address: 'a@example.com',
          subject: '件名',
          body: '本文',
        },
        { type: 'WEBHOOK' as const, url: ' https://hooks.example.com ' },
        newAction('MOVE_TO', 'resolved'),
      ],
    }
    expect(trimmed(rule).actions).toEqual([
      {
        type: 'NOTIFY',
        recipient: 'ADDRESS',
        address: 'a@example.com',
        subject: '件名',
        body: '本文',
      },
      { type: 'NOTIFY', recipient: 'REPORTER', address: null, subject: '件名', body: '本文' },
      { type: 'WEBHOOK', url: 'https://hooks.example.com' },
      { type: 'MOVE_TO', status: 'resolved' },
    ])
  })
})
