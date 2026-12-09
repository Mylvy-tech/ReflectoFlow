import { createI18n } from 'vue-i18n'
import fr from './fr.json'
import en from './en.json'

const dateTimeFormat = {
  submittedAt: {
    year: 'numeric',
    month: 'long',
    day: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  },
} as const

export const i18n = createI18n({
  legacy: false,
  locale: 'fr',
  fallbackLocale: 'en',
  messages: { fr, en },
  datetimeFormats: { fr: dateTimeFormat, en: dateTimeFormat },
})
