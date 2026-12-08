import { z } from 'zod'
import { sendJson } from '@/shared/api/http'
import type { Proposal } from './replier'

export interface ProposalEdits {
  summary: string
  details: string
  body: string
}

export type ProposalSender = (proposal: Proposal, edits: ProposalEdits) => Promise<string>

const createdSchema = z.object({ key: z.string() })
const activitySchema = z.object({ at: z.string() })

export function editsOf(proposal: Proposal): ProposalEdits {
  return proposal.kind === 'REQUEST'
    ? { summary: proposal.summary, details: proposal.details, body: '' }
    : { summary: '', details: '', body: proposal.body }
}

export const serverProposalSender: ProposalSender = async (proposal, edits) => {
  if (proposal.kind === 'REQUEST') {
    const created = await sendJson(
      'POST',
      '/api/services/{itServiceKey}/requests',
      {
        requestTypeId: proposal.requestTypeId,
        summary: edits.summary,
        details: edits.details,
        answers: Object.fromEntries(
          proposal.answers.map((answer) => [answer.fieldId, answer.value]),
        ),
        sharedWith: null,
        attachmentIds: [],
        assetIds: [],
      },
      createdSchema,
      { path: { itServiceKey: proposal.itService } },
    )
    return created.key
  }
  if (proposal.asStaff) {
    await sendJson(
      'POST',
      '/api/requests/{key}/comments',
      { body: edits.body, internal: proposal.internal, attachmentIds: [], mentionIds: [] },
      activitySchema,
      { path: { key: proposal.key } },
    )
  } else {
    await sendJson(
      'POST',
      '/api/requests/{key}/replies',
      { body: edits.body, attachmentIds: [] },
      activitySchema,
      { path: { key: proposal.key } },
    )
  }
  return proposal.key
}
