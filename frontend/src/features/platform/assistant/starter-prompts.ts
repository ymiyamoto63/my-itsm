import { isStaff, type Role } from '@/features/platform/auth'

export type StarterPrompt =
  'vpn' | 'password' | 'requestStatus' | 'summarize' | 'draftReply' | 'similar'

export function starterPromptsFor(role: Role): StarterPrompt[] {
  return isStaff(role)
    ? ['summarize', 'draftReply', 'similar']
    : ['vpn', 'password', 'requestStatus']
}
