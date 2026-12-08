import { readonly, ref, watch } from 'vue'
import type { AssistantContext } from './context'
import { serverReplier, type AssistantReplier, type AssistantReply, type PastTurn } from './replier'

type AssistantTurn =
  | { id: number; from: 'user'; text: string; context: AssistantContext | null }
  | { id: number; from: 'assistant'; reply: AssistantReply }

export type ProposalOutcome = { kind: 'sent'; key: string } | { kind: 'dismissed' }

const turns = ref<AssistantTurn[]>([])
const outcomes = ref(new Map<string, ProposalOutcome>())
const waiting = ref(false)
let lastId = 0
let generation = 0

function clear() {
  generation += 1
  turns.value = []
  outcomes.value = new Map()
  waiting.value = false
}

function proposalId(turnId: number, index: number) {
  return `${String(turnId)}:${String(index)}`
}

function historyOf(past: AssistantTurn[]): PastTurn[] {
  return past.flatMap((turn): PastTurn[] => {
    if (turn.from === 'user') return [{ from: 'USER', text: turn.text }]
    return turn.reply.kind === 'answer' ? [{ from: 'ASSISTANT', text: turn.reply.text }] : []
  })
}

export function useConversation(replier: AssistantReplier = serverReplier) {
  async function ask(text: string, context: AssistantContext | null) {
    const question = text.trim()
    if (question === '' || waiting.value) return
    const asked = generation
    const history = historyOf(turns.value)
    turns.value.push({ id: ++lastId, from: 'user', text: question, context })
    waiting.value = true
    const answerId = ++lastId
    const show = (reply: AssistantReply) => {
      if (asked !== generation) return
      const turn: AssistantTurn = { id: answerId, from: 'assistant', reply }
      const index = turns.value.findIndex((each) => each.id === answerId)
      if (index === -1) turns.value.push(turn)
      else turns.value.splice(index, 1, turn)
    }
    const reply = await replier({ text: question, context, history }, (partial) => {
      show({ kind: 'answer', text: partial, citations: [], proposals: [] })
    }).catch((): AssistantReply => ({ kind: 'failed' }))
    if (asked !== generation) return
    show(reply)
    waiting.value = false
  }

  function outcomeOf(turnId: number, index: number) {
    return outcomes.value.get(proposalId(turnId, index)) ?? null
  }

  function settle(turnId: number, index: number, outcome: ProposalOutcome) {
    outcomes.value.set(proposalId(turnId, index), outcome)
  }

  return { turns: readonly(turns), waiting: readonly(waiting), ask, clear, outcomeOf, settle }
}

export function forgetConversationWhenUserChanges(userId: () => string | undefined) {
  watch(userId, clear)
}
