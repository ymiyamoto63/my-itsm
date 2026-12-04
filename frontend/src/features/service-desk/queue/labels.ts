export const MAX_LABELS = 10
export const LABEL_MAX_LENGTH = 50

export function typedLabels(typed: string): string[] {
  return typed
    .normalize('NFKC')
    .split(/[\s,、]+/)
    .filter((word) => word !== '')
}

export function withLabels(current: string[], added: string[]): string[] | null {
  if (added.some((label) => label.length > LABEL_MAX_LENGTH)) return null
  const next = [...new Set([...current, ...added])].sort()
  return next.length > MAX_LABELS ? null : next
}
