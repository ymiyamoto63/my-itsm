type AssistantContextKind = 'request' | 'article' | 'asset' | 'alert'

export interface AssistantContext {
  kind: AssistantContextKind
  key: string
  itService?: string
}

interface RouteLike {
  name?: unknown
  params: Record<string, unknown>
}

const detailScreens: Record<
  string,
  { kind: AssistantContextKind; param: string; itServiceParam?: string }
> = {
  request: { kind: 'request', param: 'requestKey' },
  'queue-request': { kind: 'request', param: 'requestKey' },
  'portal-article': { kind: 'article', param: 'articleId', itServiceParam: 'itServiceKey' },
  asset: { kind: 'asset', param: 'assetId' },
  alert: { kind: 'alert', param: 'id' },
}

export function contextOf(route: RouteLike): AssistantContext | null {
  const screen = typeof route.name === 'string' ? detailScreens[route.name] : undefined
  if (!screen) return null
  const key = route.params[screen.param]
  if (typeof key !== 'string' || key === '') return null
  if (!screen.itServiceParam) return { kind: screen.kind, key }
  const itService = route.params[screen.itServiceParam]
  return typeof itService === 'string' && itService !== ''
    ? { kind: screen.kind, key, itService }
    : null
}
