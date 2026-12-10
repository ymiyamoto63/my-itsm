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

export interface ParsedImport {
  rows: ImportRow[]
  lines: number[]
  missingColumns: string[]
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

export function parseCsv(text: string): { cells: string[]; line: number }[] {
  const records: { cells: string[]; line: number }[] = []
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

export function readImport(text: string): ParsedImport {
  const [header, ...records] = parseCsv(text)
  const names = (header?.cells ?? []).map((name) => name.trim())
  const missingColumns = importColumns.slice(0, 2).filter((column) => !names.includes(column))
  const at = (cells: string[], column: string) => {
    const index = names.indexOf(column)
    return index < 0 ? '' : (cells[index] ?? '').trim()
  }
  const rows = records.map(({ cells }) => ({
    type: at(cells, '種類'),
    name: at(cells, '名前'),
    owner: at(cells, '利用者'),
    company: at(cells, '顧客企業'),
    organization: at(cells, '組織'),
    attributes: Object.fromEntries(
      names
        .map((name, index) => [name, (cells[index] ?? '').trim()] as const)
        .filter(
          ([name, value]) =>
            name !== '' && value !== '' && !(importColumns as readonly string[]).includes(name),
        ),
    ),
  }))
  return { rows, lines: records.map((record) => record.line), missingColumns }
}

export function importTemplate(): string {
  return `${BYTE_ORDER_MARK}${importColumns.join(',')}\r\n`
}
