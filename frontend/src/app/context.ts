import { z } from 'zod'

export type AppContext = 'tenant' | 'platform' | 'missing'

const contextSchema = z.object({ kind: z.enum(['TENANT', 'PLATFORM']) })

export async function detectContext(fetcher: typeof fetch = fetch): Promise<AppContext> {
  try {
    const response = await fetcher('api/context', {
      headers: { Accept: 'application/json' },
      credentials: 'same-origin',
    })
    if (response.status === 404) return 'missing'
    if (!response.ok) return 'tenant'
    const parsed = contextSchema.safeParse(await response.json())
    return parsed.success && parsed.data.kind === 'PLATFORM' ? 'platform' : 'tenant'
  } catch {
    return 'tenant'
  }
}
