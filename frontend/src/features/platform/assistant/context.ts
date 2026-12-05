type AssistantContextKind = 'request' | 'article' | 'asset' | 'alert'

export interface AssistantContext {
  kind: AssistantContextKind
  key: string
}

interface RouteLike {
  name?: unknown
  params: Record<string, unknown>
}

const detailScreens: Record<string, { kind: AssistantContextKind; param: string }> = {
  request: { kind: 'request', param: 'requestKey' },
  'queue-request': { kind: 'request', param: 'requestKey' },
  'portal-article': { kind: 'article', param: 'articleId' },
  asset: { kind: 'asset', param: 'assetId' },
  alert: { kind: 'alert', param: 'id' },
}

export function contextOf(route: RouteLike): AssistantContext | null {
  const screen = typeof route.name === 'string' ? detailScreens[route.name] : undefined
  const key = screen ? route.params[screen.param] : undefined
  return screen && typeof key === 'string' && key !== '' ? { kind: screen.kind, key } : null
}
