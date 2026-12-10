import { cellOf, missingColumnsOf, readCsvTable } from '@/shared/csv/csv'
import type { ParsedCsvImport } from '@/shared/ui/csv-import'

export const customerImportColumns = ['顧客企業', '組織', 'メールアドレス', '名前'] as const

export const MAX_CUSTOMER_IMPORT_ROWS = 1_000

export interface CustomerImportRow {
  company: string
  organization: string
  email: string
  name: string
}

export function readCustomerImport(text: string): ParsedCsvImport<CustomerImportRow> {
  const table = readCsvTable(text)
  return {
    rows: table.records.map((record) => ({
      company: cellOf(table, record, '顧客企業'),
      organization: cellOf(table, record, '組織'),
      email: cellOf(table, record, 'メールアドレス'),
      name: cellOf(table, record, '名前'),
    })),
    lines: table.records.map((record) => record.line),
    missingColumns: missingColumnsOf(table, ['顧客企業']),
  }
}
