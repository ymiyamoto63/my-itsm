import { z } from 'zod'
import { postForEvents } from '@/shared/api/http'
import type { AssistantContext } from './context'

const citationSchema = z.object({ n: z.number(), title: z.string(), path: z.string() })
type Citation = z.infer<typeof citationSchema>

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
  | { kind: 'answer'; text: string; citations: Citation[] }
  | { kind: 'not-connected' }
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
  const reply: { text: string; citations: Citation[]; ending: Ending | null } = {
    text: '',
    citations: [],
    ending: null,
  }
  await postForEvents(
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
      } else if (event.name === 'citations') {
        reply.citations = z.array(citationSchema).parse(JSON.parse(event.data))
      } else if (event.name === 'not-connected' || event.name === 'failed') {
        reply.ending = event.name
      } else if (event.name === 'done') {
        reply.ending ??= 'done'
      }
    },
  )
  if (reply.ending === 'not-connected') return { kind: 'not-connected' }
  if (reply.ending === 'done')
    return { kind: 'answer', text: reply.text, citations: reply.citations }
  return { kind: 'failed' }
}
