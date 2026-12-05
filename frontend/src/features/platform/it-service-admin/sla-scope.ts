export type SlaScope = '' | `type:${string}` | `plan:${string}`

export const typeScope = (id: string): SlaScope => `type:${id}`
export const planScope = (id: string): SlaScope => `plan:${id}`

export function requestTypeOf(scope: SlaScope): string | null {
  return scope.startsWith('type:') ? scope.slice('type:'.length) : null
}

export function planOf(scope: SlaScope): string | null {
  return scope.startsWith('plan:') ? scope.slice('plan:'.length) : null
}
