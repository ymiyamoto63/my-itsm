import { afterEach, describe, expect, it } from 'vitest'
import { useConversation } from '../conversation'
import type { AssistantReply } from '../replier'

const context = { kind: 'request', key: 'SYS-12' } as const

afterEach(() => {
  useConversation().clear()
})

describe('useConversation', () => {
  it('answers a question with the not-connected reply and keeps the context of the question', async () => {
    const { turns, ask } = useConversation()

    await ask('  VPN につながらない ', context)

    expect(turns.value).toEqual([
      { id: expect.any(Number), from: 'user', text: 'VPN につながらない', context },
      { id: expect.any(Number), from: 'assistant', reply: { kind: 'not-connected' } },
    ])
  })

  it('ignores a blank question', async () => {
    const { turns, ask } = useConversation()

    await ask('   ', null)

    expect(turns.value).toEqual([])
  })

  it('keeps the conversation for every user of it until cleared', async () => {
    await useConversation().ask('こんにちは', null)

    const { turns, clear } = useConversation()
    expect(turns.value).toHaveLength(2)
    clear()
    expect(turns.value).toEqual([])
  })

  it('tells that the reply failed when the replier fails', async () => {
    const { turns, ask } = useConversation(() => Promise.reject(new Error('down')))

    await ask('こんにちは', null)

    expect(turns.value.at(-1)).toMatchObject({ from: 'assistant', reply: { kind: 'failed' } })
  })

  it('takes one question at a time', async () => {
    let answer: (reply: AssistantReply) => void = () => undefined
    const { turns, waiting, ask } = useConversation(
      () => new Promise((resolve) => (answer = resolve)),
    )

    const first = ask('1 つ目', null)
    expect(waiting.value).toBe(true)
    await ask('2 つ目', null)
    answer({ kind: 'not-connected' })
    await first

    expect(waiting.value).toBe(false)
    expect(turns.value.map((turn) => turn.from)).toEqual(['user', 'assistant'])
  })

  it('drops a reply that arrives after the conversation was cleared', async () => {
    let answer: (reply: AssistantReply) => void = () => undefined
    const { turns, waiting, ask, clear } = useConversation(
      () => new Promise((resolve) => (answer = resolve)),
    )

    const pending = ask('こんにちは', null)
    clear()
    answer({ kind: 'not-connected' })
    await pending

    expect(turns.value).toEqual([])
    expect(waiting.value).toBe(false)
  })
})
