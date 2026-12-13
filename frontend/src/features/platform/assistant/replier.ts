import type { DeepReadonly } from 'vue'
import { z } from 'zod'
import { HttpError, postForEvents } from '@/shared/api/http'
import type { AssistantContext } from './context'

const citationSchema = z.object({ n: z.number(), title: z.string(), path: z.string() })
type Citation = z.infer<typeof citationSchema>

const proposalSchema = z.discriminatedUnion('kind', [
  z.object({
    kind: z.literal('REQUEST'),
    itService: z.string(),
    itServiceName: z.string(),
    requestTypeId: z.string(),
    requestTypeName: z.string(),
    summary: z.string(),
    details: z.string(),
    answers: z.array(z.object({ fieldId: z.string(), label: z.string(), value: z.string() })),
  }),
  z.object({
    kind: z.literal('REPLY'),
    key: z.string(),
    summary: z.string(),
    body: z.string(),
    internal: z.boolean(),
    asStaff: z.boolean(),
  }),
])
export type Proposal = DeepReadonly<z.infer<typeof proposalSchema>>

export interface PastTurn {
  from: 'USER' | 'ASSISTANT'
  text: string
}

export interface AssistantQuestion {
  text: string
  context: AssistantContext | null
  history: PastTurn[]
}

export type AssistantReply =
  | { kind: 'answer'; text: string; citations: Citation[]; proposals: Proposal[] }
  | { kind: 'not-connected' }
  | { kind: 'limited' }
  | { kind: 'failed' }

export type AssistantReplier = (
  question: AssistantQuestion,
  onText: (text: string) => void,
) => Promise<AssistantReply>

const textSchema = z.object({ text: z.string() })

const contextKinds = {
  request: 'REQUEST',
  article: 'ARTICLE',
  asset: 'ASSET',
  alert: 'ALERT',
} as const satisfies Record<AssistantContext['kind'], string>

type Ending = 'done' | 'not-connected' | 'failed'

export const serverReplier: AssistantReplier = async (question, onText) => {
  const reply: {
    text: string
    citations: Citation[]
    proposals: Proposal[]
    ending: Ending | null
  } = {
    text: '',
    citations: [],
    proposals: [],
    ending: null,
  }
  const sent = await postForEvents(
    '/api/assistant/replies',
    {
      history: question.history,
      text: question.text,
      context: question.context && {
        kind: contextKinds[question.context.kind],
        key: question.context.key,
        itService: question.context.itService ?? null,
      },
    },
    (event) => {
      if (event.name === 'text') {
        reply.text += textSchema.parse(JSON.parse(event.data)).text
        onText(reply.text)
      } else if (event.name === 'proposals') {
        reply.proposals = z.array(proposalSchema).parse(JSON.parse(event.data))
      } else if (event.name === 'citations') {
        reply.citations = z.array(citationSchema).parse(JSON.parse(event.data))
      } else if (event.name === 'not-connected' || event.name === 'failed') {
        reply.ending = event.name
      } else if (event.name === 'done') {
        reply.ending ??= 'done'
      }
    },
  ).then(
    () => true,
    (error: unknown) => {
      if (error instanceof HttpError && error.status === 429) return false
      throw error
    },
  )
  if (!sent) return { kind: 'limited' }
  if (reply.ending === 'not-connected') return { kind: 'not-connected' }
  if (reply.ending === 'done')
    return {
      kind: 'answer',
      text: reply.text,
      citations: reply.citations,
      proposals: reply.proposals,
    }
  return { kind: 'failed' }
}
