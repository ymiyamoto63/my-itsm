import { cellOf, missingColumnsOf, readCsvTable } from '@/shared/csv/csv'
import type { ParsedCsvImport } from '@/shared/ui/csv-import'
import { priorities, type Priority } from '@/features/service-desk/request'

export const pastRequestImportColumns = [
  '元の番号',
  '件名',
  '詳細',
  'リクエストタイプ',
  '優先度',
  '作成日時',
  '完了日時',
  '元の報告者',
  '元の顧客',
  '元の担当者',
  '対応の記録',
] as const

export const MAX_PAST_REQUEST_IMPORT_ROWS = 10_000

export interface PastRequestCsvRow {
  originalKey: string
  summary: string
  details: string
  requestType: string
  priority: string
  createdAt: string
  closedAt: string
  originalReporter: string
  originalCustomer: string
  originalAssignee: string
  log: string
}

export interface PastRequestImportRow extends Omit<PastRequestCsvRow, 'requestType' | 'priority'> {
  requestTypeId: string | null
  priority: Priority
}

export interface RequestTypeChoice {
  id: string
  name: string
}

export function readPastRequestImport(text: string): ParsedCsvImport<PastRequestCsvRow> {
  const table = readCsvTable(text)
  return {
    rows: table.records.map((record) => ({
      originalKey: cellOf(table, record, '元の番号'),
      summary: cellOf(table, record, '件名'),
      details: cellOf(table, record, '詳細'),
      requestType: cellOf(table, record, 'リクエストタイプ').trim(),
      priority: cellOf(table, record, '優先度').trim(),
      createdAt: cellOf(table, record, '作成日時'),
      closedAt: cellOf(table, record, '完了日時'),
      originalReporter: cellOf(table, record, '元の報告者'),
      originalCustomer: cellOf(table, record, '元の顧客'),
      originalAssignee: cellOf(table, record, '元の担当者'),
      log: cellOf(table, record, '対応の記録'),
    })),
    lines: table.records.map((record) => record.line),
    missingColumns: missingColumnsOf(table, ['元の番号', '件名', '作成日時']),
  }
}

export function distinctValues(rows: PastRequestCsvRow[], field: 'requestType' | 'priority') {
  return [...new Set(rows.map((row) => row[field]).filter((value) => value !== ''))]
}

function normalized(text: string) {
  return text.normalize('NFKC').trim().toLowerCase()
}

export function guessRequestType(value: string, types: RequestTypeChoice[]): string | null {
  return types.find((type) => normalized(type.name) === normalized(value))?.id ?? null
}

export function guessPriority(value: string, labels: Record<Priority, string>): Priority {
  return (
    priorities.find(
      (priority) =>
        normalized(priority) === normalized(value) ||
        normalized(labels[priority]) === normalized(value),
    ) ?? 'MEDIUM'
  )
}

export function toImportRows(
  rows: PastRequestCsvRow[],
  requestTypes: Record<string, string | null>,
  priorityOf: Record<string, Priority>,
): PastRequestImportRow[] {
  return rows.map(({ requestType, priority, ...rest }) => ({
    ...rest,
    requestTypeId: requestTypes[requestType] ?? null,
    priority: priorityOf[priority] ?? 'MEDIUM',
  }))
}
