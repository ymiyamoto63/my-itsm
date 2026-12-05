import { describe, expect, it } from 'vitest'
import { starterPromptsFor } from '../starter-prompts'

describe('starterPromptsFor', () => {
  it('suggests self-help questions to a customer', () => {
    expect(starterPromptsFor('CUSTOMER')).toEqual(['vpn', 'password', 'requestStatus'])
  })

  it.each(['AGENT', 'ADMIN'] as const)('suggests handling work to a %s', (role) => {
    expect(starterPromptsFor(role)).toEqual(['summarize', 'draftReply', 'similar'])
  })
})
