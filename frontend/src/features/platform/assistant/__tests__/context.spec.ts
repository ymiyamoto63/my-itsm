import { describe, expect, it } from 'vitest'
import { contextOf } from '../context'

describe('contextOf', () => {
  it.each([
    ['request', { requestKey: 'SYS-12' }, { kind: 'request', key: 'SYS-12' }],
    ['queue-request', { requestKey: 'NET-3' }, { kind: 'request', key: 'NET-3' }],
    [
      'portal-article',
      { itServiceKey: 'SYS', articleId: 'a1' },
      { kind: 'article', key: 'a1', itService: 'SYS' },
    ],
    ['asset', { assetId: 'x9' }, { kind: 'asset', key: 'x9' }],
    ['alert', { id: 'al1' }, { kind: 'alert', key: 'al1' }],
  ])('makes the %s detail screen the context', (name, params, context) => {
    expect(contextOf({ name, params })).toEqual(context)
  })

  it('gives no context on lists and other screens', () => {
    expect(contextOf({ name: 'queue', params: {} })).toBeNull()
    expect(contextOf({ name: 'home', params: {} })).toBeNull()
    expect(contextOf({ name: undefined, params: {} })).toBeNull()
  })

  it('gives no context when the detail screen lacks its key', () => {
    expect(contextOf({ name: 'request', params: {} })).toBeNull()
    expect(contextOf({ name: 'request', params: { requestKey: '' } })).toBeNull()
    expect(contextOf({ name: 'request', params: { requestKey: ['SYS-1'] } })).toBeNull()
  })
})
