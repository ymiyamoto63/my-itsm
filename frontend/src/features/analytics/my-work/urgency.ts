export function urgentFirst<T extends { key: string }>(
  requests: readonly T[],
  remainingOf: (key: string) => number | undefined,
): T[] {
  const rank = (request: T) => remainingOf(request.key) ?? Number.POSITIVE_INFINITY
  return [...requests].sort((first, second) => rank(first) - rank(second))
}
