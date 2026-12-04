import { describe, expect, it } from 'vitest'
import type { Account } from '../api'
import { changeToSave, draftOf } from '../account-draft'

const account: Account = {
  id: '0193a1f2-7c4e-7b2a-9d1e-3f5a6b7c8d9e',
  email: 'agent@example.com',
  displayName: 'エージェント 花子',
  role: 'AGENT',
  status: 'ACTIVE',
}

describe('account drafts', () => {
  it('starts from the saved account and treats only deactivated accounts as inactive', () => {
    expect(draftOf(account)).toEqual({
      id: account.id,
      displayName: 'エージェント 花子',
      role: 'AGENT',
      active: true,
    })
    expect(draftOf({ ...account, status: 'INVITED' }).active).toBe(true)
    expect(draftOf({ ...account, status: 'DEACTIVATED' }).active).toBe(false)
  })

  it('saves only a real change with a name', () => {
    const draft = draftOf(account)

    expect(changeToSave(account, draft)).toBeNull()
    expect(changeToSave(account, { ...draft, displayName: ' エージェント 花子 ' })).toBeNull()
    expect(changeToSave(account, { ...draft, displayName: '  ' })).toBeNull()
    expect(changeToSave(account, { ...draft, displayName: ' 花子 ' })).toEqual({
      ...draft,
      displayName: '花子',
    })
    expect(changeToSave(account, { ...draft, role: 'ADMIN' })?.role).toBe('ADMIN')
    expect(changeToSave(account, { ...draft, active: false })?.active).toBe(false)
  })
})
