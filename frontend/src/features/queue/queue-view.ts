import { queueViews, type QueueView } from '@/features/request'

export function queueViewOf(query: unknown): QueueView {
  const view = typeof query === 'string' ? query.toUpperCase() : ''
  return queueViews.find((candidate) => candidate === view) ?? 'MINE'
}
