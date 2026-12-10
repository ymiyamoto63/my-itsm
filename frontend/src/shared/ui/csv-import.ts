export interface CsvImportOutcome {
  problems: { row: number; problem: string }[]
}

export interface ParsedCsvImport<Row> {
  rows: Row[]
  lines: number[]
  missingColumns: string[]
}
