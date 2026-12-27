import { localDate } from '@/features/analytics/work-log/work-time'

export interface CsvRecord {
  cells: string[]
  line: number
}

export interface CsvTable {
  columns: string[]
  records: CsvRecord[]
}

const BYTE_ORDER_MARK = String.fromCodePoint(0xfeff)

export function decodeCsv(bytes: Uint8Array): string {
  let text: string
  try {
    text = new TextDecoder('utf-8', { fatal: true }).decode(bytes)
  } catch {
    text = new TextDecoder('shift_jis').decode(bytes)
  }
  return text.startsWith(BYTE_ORDER_MARK) ? text.slice(1) : text
}

export function parseCsv(text: string): CsvRecord[] {
  const records: CsvRecord[] = []
  let cells: string[] = []
  let cell = ''
  let quoted = false
  let line = 1
  let startLine = 1
  for (let index = 0; index < text.length; index++) {
    const char = text.charAt(index)
    if (quoted) {
      if (char === '"' && text.charAt(index + 1) === '"') {
        cell += '"'
        index++
      } else if (char === '"') {
        quoted = false
      } else {
        if (char === '\n') line++
        cell += char
      }
    } else if (char === '"' && cell === '') {
      quoted = true
    } else if (char === ',') {
      cells.push(cell)
      cell = ''
    } else if (char === '\n' || char === '\r') {
      if (char === '\r' && text.charAt(index + 1) === '\n') index++
      cells.push(cell)
      records.push({ cells, line: startLine })
      cells = []
      cell = ''
      line++
      startLine = line
    } else {
      cell += char
    }
  }
  if (cell !== '' || cells.length > 0) {
    cells.push(cell)
    records.push({ cells, line: startLine })
  }
  return records.filter((record) => record.cells.some((value) => value.trim() !== ''))
}

export function readCsvTable(text: string): CsvTable {
  const [header, ...records] = parseCsv(text)
  return { columns: (header?.cells ?? []).map((name) => name.trim()), records }
}

export function cellOf(table: CsvTable, record: CsvRecord, column: string): string {
  const index = table.columns.indexOf(column)
  return index < 0 ? '' : (record.cells[index] ?? '').trim()
}

export function missingColumnsOf(table: CsvTable, required: readonly string[]): string[] {
  return required.filter((column) => !table.columns.includes(column))
}

export function csvTemplate(columns: readonly string[]): string {
  return columns.length === 0 ? localDate(new Date()) : `${BYTE_ORDER_MARK}${columns.join(',')}\r\n`
}
