import type { Account, AccountChange } from './api'

export const searchLimit = 200

export function draftOf(account: Account): AccountChange {
  return {
    id: account.id,
    displayName: account.displayName,
    role: account.role,
    active: account.status !== 'DEACTIVATED',
  }
}

export function changeToSave(account: Account, draft: AccountChange): AccountChange | null {
  const change = { ...draft, displayName: draft.displayName.trim() }
  if (change.displayName === '') return null
  const saved = draftOf(account)
  return change.displayName === saved.displayName &&
    change.role === saved.role &&
    change.active === saved.active
    ? null
    : change
}
