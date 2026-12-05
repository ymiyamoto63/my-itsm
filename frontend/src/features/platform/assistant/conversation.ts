import { readonly, ref, watch } from 'vue'
import type { AssistantContext } from './context'
import { notConnectedReplier, type AssistantReplier, type AssistantReply } from './replier'

type AssistantTurn =
  | { id: number; from: 'user'; text: string; context: AssistantContext | null }
  | { id: number; from: 'assistant'; reply: AssistantReply }

const turns = ref<AssistantTurn[]>([])
const waiting = ref(false)
let lastId = 0
let generation = 0

function clear() {
  generation += 1
  turns.value = []
  waiting.value = false
}

export function useConversation(replier: AssistantReplier = notConnectedReplier) {
  async function ask(text: string, context: AssistantContext | null) {
    const question = text.trim()
    if (question === '' || waiting.value) return
    const asked = generation
    turns.value.push({ id: ++lastId, from: 'user', text: question, context })
    waiting.value = true
    const reply = await replier({ text: question, context }).catch((): AssistantReply => ({
      kind: 'failed',
    }))
    if (asked !== generation) return
    turns.value.push({ id: ++lastId, from: 'assistant', reply })
    waiting.value = false
  }

  return { turns: readonly(turns), waiting: readonly(waiting), ask, clear }
}

export function forgetConversationWhenUserChanges(userId: () => string | undefined) {
  watch(userId, clear)
}
