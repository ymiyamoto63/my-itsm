import { describe, expect, it } from 'vitest'
import { HttpError } from '@/shared/api/http'
import {
  attachmentUrl,
  previewUrl,
  MAX_ATTACHMENT_BYTES,
  useAttachmentDrafts,
  type Attachment,
} from '../attachments'

function file(name: string, size: number): File {
  return new File([new Uint8Array(size)], name)
}

function saved(id: string, name: string): Attachment {
  return { id, fileName: name, contentType: 'text/plain', size: 1, image: false }
}

function flush() {
  return new Promise((resolve) => setTimeout(resolve, 0))
}

describe('attachmentUrl', () => {
  it('points at the download of the file', () => {
    expect(attachmentUrl({ id: 'a/b' })).toBe('/api/attachments/a%2Fb')
  })

  it('shows images from their preview', () => {
    expect(previewUrl({ id: 'a/b' })).toBe('/api/attachments/a%2Fb/preview')
  })
})

describe('useAttachmentDrafts', () => {
  it('uploads each file and sends only the uploaded ones', async () => {
    const drafts = useAttachmentDrafts((upload) =>
      upload.name === 'broken.txt'
        ? Promise.reject(new HttpError(500))
        : Promise.resolve(saved(upload.name, upload.name)),
    )

    drafts.add([file('a.txt', 1), file('broken.txt', 1)])

    expect(drafts.uploading.value).toBe(true)
    expect(drafts.ready.value).toBe(false)
    await flush()
    expect(drafts.uploading.value).toBe(false)
    expect(drafts.ready.value).toBe(true)
    expect(drafts.ids.value).toEqual(['a.txt'])
    expect(drafts.drafts.value.map((draft) => draft.problem)).toEqual([undefined, 'failed'])
  })

  it('does not upload empty or too large files', async () => {
    const uploaded: string[] = []
    const drafts = useAttachmentDrafts((upload) => {
      uploaded.push(upload.name)
      return Promise.resolve(saved(upload.name, upload.name))
    })

    drafts.add([file('empty.txt', 0), file('big.bin', MAX_ATTACHMENT_BYTES + 1)])
    await flush()

    expect(uploaded).toEqual([])
    expect(drafts.drafts.value.map((draft) => draft.problem)).toEqual(['empty', 'tooLarge'])
    expect(drafts.uploading.value).toBe(false)
  })

  it('treats a file the server finds too large like one found here', async () => {
    const drafts = useAttachmentDrafts(() => Promise.reject(new HttpError(413)))

    drafts.add([file('big.bin', 1)])
    await flush()

    expect(drafts.drafts.value[0]?.problem).toBe('tooLarge')
  })

  it('removes drafts and limits how many are sent at once', async () => {
    const drafts = useAttachmentDrafts((upload) => Promise.resolve(saved(upload.name, upload.name)))

    drafts.add(Array.from({ length: 11 }, (_, n) => file(`${String(n)}.txt`, 1)))
    await flush()
    expect(drafts.tooMany.value).toBe(true)
    expect(drafts.ready.value).toBe(false)

    drafts.remove(drafts.drafts.value[0]?.key ?? -1)
    expect(drafts.tooMany.value).toBe(false)
    expect(drafts.ids.value).toHaveLength(10)

    drafts.removeSent(drafts.drafts.value)
    expect(drafts.drafts.value).toEqual([])
  })

  it('removes the sent files and keeps the one added while they were being sent', async () => {
    const drafts = useAttachmentDrafts((upload) => Promise.resolve(saved(upload.name, upload.name)))
    drafts.add([file('sent.txt', 1), file('empty.txt', 0)])
    await flush()
    const sent = drafts.drafts.value

    drafts.add([file('next.txt', 1)])
    await flush()
    drafts.removeSent(sent)

    expect(drafts.drafts.value.map((draft) => draft.fileName)).toEqual(['next.txt'])
  })

  it('adds the files dropped on it', async () => {
    const drafts = useAttachmentDrafts((upload) => Promise.resolve(saved(upload.name, upload.name)))
    const dropped = Object.assign(new Event('drop'), {
      dataTransfer: { files: [file('dropped.txt', 1)] },
    }) as unknown as DragEvent

    drafts.addDropped(dropped)
    await flush()

    expect(drafts.ids.value).toEqual(['dropped.txt'])
  })

  it('adds the images pasted into it but leaves pasted text alone', async () => {
    const drafts = useAttachmentDrafts((upload) => Promise.resolve(saved(upload.name, upload.name)))
    function paste(types: string[]) {
      return Object.assign(new Event('paste', { cancelable: true }), {
        clipboardData: { files: [file('image.png', 1)], types },
      }) as unknown as ClipboardEvent
    }
    const image = paste(['Files'])
    const text = paste(['text/plain', 'Files'])
    const nothing = Object.assign(new Event('paste', { cancelable: true }), {
      clipboardData: null,
    }) as unknown as ClipboardEvent

    drafts.addPasted(image)
    drafts.addPasted(text)
    drafts.addPasted(nothing)
    await flush()

    expect(drafts.ids.value).toEqual(['image.png'])
    expect(image.defaultPrevented).toBe(true)
    expect(text.defaultPrevented).toBe(false)
  })
})
