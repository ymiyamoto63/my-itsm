import { createI18n } from 'vue-i18n'
import { authMessages } from '@/features/auth'
import { portalMessages } from '@/features/portal'
import { projectAdminMessages } from '@/features/project-admin'
import { sharedMessages } from '@/shared/i18n/messages'

export const i18n = createI18n({
  legacy: false,
  locale: 'ja',
  messages: {
    ja: { ...sharedMessages, ...authMessages, ...portalMessages, ...projectAdminMessages },
  },
})
