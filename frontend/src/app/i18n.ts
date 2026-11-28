import { createI18n } from 'vue-i18n'
import { ja } from '@/shared/i18n/ja'

export const i18n = createI18n({
  legacy: false,
  locale: 'ja',
  messages: { ja },
})
