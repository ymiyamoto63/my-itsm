import { computed, ref } from 'vue'
import { z } from 'zod'
import { HttpError, sendFile } from '@/shared/api/http'

export const MAX_ATTACHMENT_BYTES = 10 * 1024 * 1024
export const MAX_ATTACHMENTS_PER_COMMENT = 10

export const attachmentSchema = z.object({
  id: z.string(),
  fileName: z.string(),
  contentType: z.string(),
  size: z.number(),
  image: z.boolean(),
})

export type Attachment = z.infer<typeof attachmentSchema>

export function attachmentUrl(attachment: Pick<Attachment, 'id'>): string {
  return `/api/attachments/${encodeURIComponent(attachment.id)}`
}

export function previewUrl(attachment: Pick<Attachment, 'id'>): string {
  return `${attachmentUrl(attachment)}/preview`
}

const sizeFormat = new Intl.NumberFormat('ja-JP', { maximumFractionDigits: 1 })

export function formatSize(bytes: number): string {
  if (bytes < 1024) return `${String(bytes)} B`
  if (bytes < 1024 * 1024) return `${sizeFormat.format(bytes / 1024)} KB`
  return `${sizeFormat.format(bytes / (1024 * 1024))} MB`
}

export type DraftProblem = 'tooLarge' | 'empty' | 'failed'

export interface AttachmentDraft {
  key: number
  fileName: string
  size: number
  saved?: Attachment
  problem?: DraftProblem
}

type Upload = (file: File) => Promise<Attachment>

function uploadAttachment(file: File): Promise<Attachment> {
  return sendFile('/api/attachments', 'file', file, attachmentSchema)
}

function problemOf(file: File): DraftProblem | undefined {
  if (file.size === 0) return 'empty'
  if (file.size > MAX_ATTACHMENT_BYTES) return 'tooLarge'
  return undefined
}

export function useAttachmentDrafts(upload: Upload = uploadAttachment) {
  const drafts = ref<AttachmentDraft[]>([])
  let nextKey = 0

  function update(key: number, change: Partial<AttachmentDraft>) {
    drafts.value = drafts.value.map((draft) =>
      draft.key === key ? { ...draft, ...change } : draft,
    )
  }

  function add(files: Iterable<File>) {
    for (const file of files) {
      const key = nextKey++
      const problem = problemOf(file)
      drafts.value = [...drafts.value, { key, fileName: file.name, size: file.size, problem }]
      if (problem !== undefined) continue
      upload(file).then(
        (saved) => {
          update(key, { saved })
        },
        (error: unknown) => {
          update(key, {
            problem: error instanceof HttpError && error.status === 413 ? 'tooLarge' : 'failed',
          })
        },
      )
    }
  }

  function removeDraft(key: number) {
    drafts.value = drafts.value.filter((draft) => draft.key !== key)
  }

  function clear() {
    drafts.value = []
  }

  const uploading = computed(() =>
    drafts.value.some((draft) => draft.saved === undefined && draft.problem === undefined),
  )
  const ids = computed(() => drafts.value.flatMap((draft) => (draft.saved ? [draft.saved.id] : [])))
  const tooMany = computed(() => ids.value.length > MAX_ATTACHMENTS_PER_COMMENT)

  const ready = computed(() => !uploading.value && !tooMany.value)

  function addDropped(event: DragEvent) {
    add(event.dataTransfer?.files ?? [])
  }

  function addPasted(event: ClipboardEvent) {
    const data = event.clipboardData
    if (data === null || data.files.length === 0 || data.types.includes('text/plain')) return
    event.preventDefault()
    add(data.files)
  }

  return {
    drafts,
    add,
    addDropped,
    addPasted,
    remove: removeDraft,
    clear,
    uploading,
    ids,
    tooMany,
    ready,
  }
}

export type AttachmentDrafts = ReturnType<typeof useAttachmentDrafts>
