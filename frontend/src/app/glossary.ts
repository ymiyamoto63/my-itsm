import { i18n } from './i18n'
import { glossaryCategoryIds, type GlossaryCategoryId } from './glossary-messages'

interface GlossaryEntry {
  term: string
  aliases: string[]
  definition: string
}

interface GlossaryGroup {
  id: GlossaryCategoryId
  label: string
  lead: string
  terms: GlossaryEntry[]
}

type Message = Parameters<typeof i18n.global.rt>[0]

function text(message: unknown) {
  return typeof message === 'string' ? message : i18n.global.rt(message as Message)
}

function termsOf(id: GlossaryCategoryId): GlossaryEntry[] {
  const terms: unknown = i18n.global.tm(`glossary.categories.${id}.terms`)
  if (!Array.isArray(terms)) return []
  return terms.map((raw: { term: unknown; aliases?: unknown[]; definition: unknown }) => ({
    term: text(raw.term),
    aliases: (raw.aliases ?? []).map(text),
    definition: text(raw.definition),
  }))
}

export function glossaryFor(query: string): GlossaryGroup[] {
  const words = query.trim().toLowerCase().split(/\s+/).filter(Boolean)
  return glossaryCategoryIds
    .map((id) => ({
      id,
      label: i18n.global.t(`glossary.categories.${id}.label`),
      lead: i18n.global.t(`glossary.categories.${id}.lead`),
      terms: termsOf(id).filter((entry) => {
        const haystack = [entry.term, ...entry.aliases, entry.definition].join('\n').toLowerCase()
        return words.every((word) => haystack.includes(word))
      }),
    }))
    .filter((group) => group.terms.length > 0)
}
