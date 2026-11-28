import { QueryClient } from '@tanstack/vue-query'
import { HttpError } from '@/shared/api/http'

export function createAppQueryClient(): QueryClient {
  return new QueryClient({
    defaultOptions: {
      queries: {
        retry: (failureCount, error) =>
          !(error instanceof HttpError && error.status < 500) && failureCount < 2,
      },
    },
  })
}
