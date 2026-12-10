import { cellOf, missingColumnsOf, readCsvTable } from '@/shared/csv/csv'
import type { ParsedCsvImport } from '@/shared/ui/csv-import'

export const importColumns = ['種類', '名前', '利用者', '顧客企業', '組織'] as const

export const MAX_IMPORT_ROWS = 1_000

export interface ImportRow {
  type: string
  name: string
  owner: string
  company: string
  organization: string
  attributes: Record<string, string>
}

export function readImport(text: string): ParsedCsvImport<ImportRow> {
  const table = readCsvTable(text)
  const rows = table.records.map((record) => ({
    type: cellOf(table, record, '種類'),
    name: cellOf(table, record, '名前'),
    owner: cellOf(table, record, '利用者'),
    company: cellOf(table, record, '顧客企業'),
    organization: cellOf(table, record, '組織'),
    attributes: Object.fromEntries(
      table.columns
        .map((name) => [name, cellOf(table, record, name)] as const)
        .filter(
          ([name, value]) =>
            name !== '' && value !== '' && !(importColumns as readonly string[]).includes(name),
        ),
    ),
  }))
  return {
    rows,
    lines: table.records.map((record) => record.line),
    missingColumns: missingColumnsOf(table, importColumns.slice(0, 2)),
  }
}
