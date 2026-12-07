import { afterEach, describe, expect, it } from 'vitest'
import { confirmAction, pendingConfirmation } from '../confirm'

afterEach(() => {
  pendingConfirmation.value?.answer(false)
})

describe('confirmAction', () => {
  it('waits for the answer and closes the question', async () => {
    const answer = confirmAction({ message: '消しますか?', action: '削除' })
    expect(pendingConfirmation.value?.message).toBe('消しますか?')

    pendingConfirmation.value?.answer(true)

    await expect(answer).resolves.toBe(true)
    expect(pendingConfirmation.value).toBeNull()
  })

  it('declines an open question when another one is asked', async () => {
    const first = confirmAction({ message: '1 つ目', action: '削除' })
    const second = confirmAction({ message: '2 つ目', action: '削除' })

    await expect(first).resolves.toBe(false)
    expect(pendingConfirmation.value?.message).toBe('2 つ目')
    pendingConfirmation.value?.answer(true)
    await expect(second).resolves.toBe(true)
  })
})
