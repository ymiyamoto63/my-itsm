import { afterEach, describe, expect, it } from 'vitest'
import { nextTick, ref } from 'vue'
import { useStoredDraft } from '../stored-draft'

afterEach(() => {
  localStorage.clear()
})

describe('useStoredDraft', () => {
  it('keeps what was typed under its key and brings it back', async () => {
    const draft = useStoredDraft('draft.reply.staff.NET-1')
    draft.value = '調べています'
    await nextTick()

    expect(useStoredDraft('draft.reply.staff.NET-1').value).toBe('調べています')
    expect(useStoredDraft('draft.reply.staff.NET-2').value).toBe('')
  })

  it('switches to the draft of the new key and forgets a cleared draft', async () => {
    localStorage.setItem('draft.reply.staff.NET-2', JSON.stringify('別の下書き'))
    const key = ref('draft.reply.staff.NET-1')
    const draft = useStoredDraft(key)
    draft.value = '書きかけ'
    await nextTick()

    key.value = 'draft.reply.staff.NET-2'
    await nextTick()
    expect(draft.value).toBe('別の下書き')

    draft.value = '  '
    await nextTick()
    expect(localStorage.getItem('draft.reply.staff.NET-2')).toBeNull()
    expect(localStorage.getItem('draft.reply.staff.NET-1')).toBe(JSON.stringify('書きかけ'))
  })
})
