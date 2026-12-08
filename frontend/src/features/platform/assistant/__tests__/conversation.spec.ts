import { afterEach, describe, expect, it } from 'vitest'
import { useConversation } from '../conversation'
import type { AssistantQuestion, AssistantReplier, AssistantReply } from '../replier'

const context = { kind: 'request', key: 'SYS-12' } as const
const notConnected: AssistantReplier = () => Promise.resolve({ kind: 'not-connected' })

afterEach(() => {
  useConversation(notConnected).clear()
})

describe('useConversation', () => {
  it('answers a question with the not-connected reply and keeps the context of the question', async () => {
    const { turns, ask } = useConversation(notConnected)

    await ask('  VPN につながらない ', context)

    expect(turns.value).toEqual([
      { id: expect.any(Number), from: 'user', text: 'VPN につながらない', context },
      { id: expect.any(Number), from: 'assistant', reply: { kind: 'not-connected' } },
    ])
  })

  it('ignores a blank question', async () => {
    const { turns, ask } = useConversation(notConnected)

    await ask('   ', null)

    expect(turns.value).toEqual([])
  })

  it('keeps the conversation for every user of it until cleared', async () => {
    await useConversation(notConnected).ask('こんにちは', null)

    const { turns, clear } = useConversation(notConnected)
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

  it('shows the answer while it streams and sends the earlier answers as history', async () => {
    const asked: AssistantQuestion[] = []
    const seen: string[] = []
    const { turns, ask } = useConversation((question, onText) => {
      asked.push(question)
      onText('途中')
      const last = turns.value.at(-1)
      if (last?.from === 'assistant' && last.reply.kind === 'answer') seen.push(last.reply.text)
      return Promise.resolve({
        kind: 'answer',
        text: `答え ${String(asked.length)}`,
        citations: [],
        proposals: [],
      })
    })

    await ask('1 つ目', context)
    await ask('2 つ目', null)

    expect(seen).toEqual(['途中', '途中'])
    expect(asked[1]).toEqual({
      text: '2 つ目',
      context: null,
      history: [
        { from: 'USER', text: '1 つ目' },
        { from: 'ASSISTANT', text: '答え 1' },
      ],
    })
    expect(turns.value.map((turn) => turn.from)).toEqual(['user', 'assistant', 'user', 'assistant'])
  })

  it('remembers what became of each proposal until the conversation is cleared', async () => {
    const { turns, ask, outcomeOf, settle, clear } = useConversation(notConnected)
    await ask('依頼を出して', null)
    const answer = turns.value[1]?.id ?? -1

    settle(answer, 1, { kind: 'sent', key: 'NET-4' })

    expect(outcomeOf(answer, 1)).toEqual({ kind: 'sent', key: 'NET-4' })
    expect(outcomeOf(answer, 0)).toBeNull()
    clear()
    expect(outcomeOf(answer, 1)).toBeNull()
  })
})
