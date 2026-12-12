import type { FileKind } from './api'

export const MAX_FILE_BYTES = 10 * 1024 * 1024
export const MAX_FILES_AT_ONCE = 20

type DraftProblem = 'tooLarge' | 'empty'

export interface FileDraft {
  key: number
  file: File
  title: string
  kind: FileKind
  problem?: DraftProblem
}

export function titleOf(fileName: string): string {
  return fileName.replace(/\.[^.]+$/, '') || fileName
}

export function kindOf(fileName: string): FileKind {
  if (/日報|日次|daily/i.test(fileName)) return 'DAILY_REPORT'
  if (/月報|月次|monthly/i.test(fileName)) return 'MONTHLY_REPORT'
  if (/マニュアル|手順書|manual/i.test(fileName)) return 'MANUAL'
  return 'OTHER'
}

function problemOf(file: File): DraftProblem | undefined {
  if (file.size === 0) return 'empty'
  if (file.size > MAX_FILE_BYTES) return 'tooLarge'
  return undefined
}

export function addDrafts(
  drafts: readonly FileDraft[],
  files: Iterable<File>,
  nextKey: () => number,
): { drafts: FileDraft[]; overflow: boolean } {
  const added = [...drafts]
  let overflow = false
  for (const file of files) {
    if (added.length >= MAX_FILES_AT_ONCE) {
      overflow = true
      break
    }
    const problem = problemOf(file)
    added.push({
      key: nextKey(),
      file,
      title: titleOf(file.name),
      kind: kindOf(file.name),
      ...(problem === undefined ? {} : { problem }),
    })
  }
  return { drafts: added, overflow }
}

export function readyToSend(drafts: readonly FileDraft[]): boolean {
  return (
    drafts.length > 0 &&
    drafts.every((draft) => draft.problem === undefined && draft.title.trim() !== '')
  )
}
