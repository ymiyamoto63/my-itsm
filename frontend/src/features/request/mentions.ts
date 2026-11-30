export interface Mentionable {
  id: string
  displayName: string
}

const TYPING_MENTION = /(?:^|\s)@([^\s@]*)$/u

export function mentionQuery(textBeforeCaret: string): string | null {
  return TYPING_MENTION.exec(textBeforeCaret)?.[1] ?? null
}

export function mentionCandidates(
  people: readonly Mentionable[],
  query: string,
  limit = 6,
): Mentionable[] {
  const wanted = query.toLowerCase()
  return people
    .filter((person) => person.displayName.toLowerCase().includes(wanted))
    .slice(0, limit)
}

export function insertMention(
  body: string,
  caret: number,
  person: Mentionable,
): { body: string; caret: number } {
  const before = body.slice(0, caret)
  const query = mentionQuery(before) ?? ''
  const start = caret - query.length - 1
  const inserted = `@${person.displayName} `
  return {
    body: body.slice(0, start) + inserted + body.slice(caret),
    caret: start + inserted.length,
  }
}

export function mentionedIds(body: string, chosen: readonly Mentionable[]): string[] {
  return [
    ...new Set(
      chosen.filter((person) => body.includes(`@${person.displayName}`)).map((person) => person.id),
    ),
  ]
}
