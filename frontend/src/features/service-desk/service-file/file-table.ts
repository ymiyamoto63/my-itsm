import type { ServiceFile } from './api'

export type SortColumn =
  'title' | 'kind' | 'fileName' | 'size' | 'uploadedAt' | 'expiresAt' | 'state' | 'uploader'
type SortDirection = 'ascending' | 'descending'

export interface FileSort {
  column: SortColumn
  direction: SortDirection
}

export const newestFirst: FileSort = { column: 'uploadedAt', direction: 'descending' }

const collator = new Intl.Collator('ja-JP', { numeric: true })

const kindOrder = { DAILY_REPORT: 0, MONTHLY_REPORT: 1, MANUAL: 2, OTHER: 3 } as const

function valueOf(file: ServiceFile, column: SortColumn): string | number | null {
  if (column === 'kind') return kindOrder[file.kind]
  if (column === 'size') return file.size
  if (column === 'uploadedAt') return Date.parse(file.uploadedAt)
  if (column === 'expiresAt') return file.expiresAt === null ? null : Date.parse(file.expiresAt)
  return file[column]
}

function compare(a: string | number, b: string | number): number {
  if (typeof a === 'number' && typeof b === 'number') return a - b
  return collator.compare(String(a), String(b))
}

export function sortFiles(files: readonly ServiceFile[], sort: FileSort): ServiceFile[] {
  const sign = sort.direction === 'ascending' ? 1 : -1
  return [...files].sort((left, right) => {
    const a = valueOf(left, sort.column)
    const b = valueOf(right, sort.column)
    if (a === null || b === null) return a === b ? 0 : a === null ? 1 : -1
    return sign * compare(a, b)
  })
}

export function nextSort(current: FileSort, column: SortColumn): FileSort {
  if (current.column !== column) return { column, direction: 'ascending' }
  return { column, direction: current.direction === 'ascending' ? 'descending' : 'ascending' }
}
