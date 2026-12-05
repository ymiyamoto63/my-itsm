import type { AssistantContext } from './context'

interface AssistantQuestion {
  text: string
  context: AssistantContext | null
}

export type AssistantReply = { kind: 'not-connected' } | { kind: 'failed' }

export type AssistantReplier = (question: AssistantQuestion) => Promise<AssistantReply>

export const notConnectedReplier: AssistantReplier = () =>
  Promise.resolve({ kind: 'not-connected' })
