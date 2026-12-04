export const BULK_LIMIT = 50

export interface StatusChoice {
  name: string
  applicable: number
}

export function statusChoices(requests: { nextStatuses: { name: string }[] }[]): StatusChoice[] {
  const counts = new Map<string, number>()
  for (const request of requests) {
    for (const name of new Set(request.nextStatuses.map((status) => status.name))) {
      counts.set(name, (counts.get(name) ?? 0) + 1)
    }
  }
  return [...counts]
    .map(([name, applicable]) => ({ name, applicable }))
    .sort((a, b) => b.applicable - a.applicable || a.name.localeCompare(b.name, 'ja'))
}
