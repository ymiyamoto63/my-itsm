import { useQueryClient, type QueryClient } from '@tanstack/vue-query'
import { toValue, watchEffect, type MaybeRefOrGetter } from 'vue'

export function useRequestUpdates(viewerId: MaybeRefOrGetter<string | undefined>) {
  const queryClient = useQueryClient()
  watchEffect((onCleanup) => {
    if (toValue(viewerId) === undefined) {
      return
    }
    const source = new EventSource('/api/updates')
    followRequestUpdates(source, queryClient)
    onCleanup(() => {
      source.close()
    })
  })
}

export function followRequestUpdates(source: EventTarget, queryClient: QueryClient) {
  const refresh = (...queryKeys: string[][]) =>
    Promise.all(queryKeys.map((queryKey) => queryClient.invalidateQueries({ queryKey })))
  let reconnecting = false
  source.addEventListener('open', () => {
    if (reconnecting) {
      void refresh(['requests'], ['queue'])
    }
    reconnecting = true
  })
  source.addEventListener('request-changed', (event) => {
    if (event instanceof MessageEvent && typeof event.data === 'string') {
      void refresh(
        ['requests', event.data],
        ['requests', 'mine'],
        ['requests', 'approvals'],
        ['queue'],
      )
    }
  })
}
