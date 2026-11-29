<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { cardClass, primaryButtonClass } from '@/shared/ui/classes'
import { useComment, type CommentAuthor } from './api'
import { formatSize, MAX_ATTACHMENTS_PER_COMMENT, useAttachmentDrafts } from './attachments'

const props = defineProps<{ requestKey: string; author: CommentAuthor }>()

const { t } = useI18n()
const comment = useComment(() => props.requestKey, props.author)
const internal = ref(false)
const body = ref('')
const attachments = useAttachmentDrafts()
const canSend = computed(
  () =>
    (body.value.trim() !== '' || attachments.ids.value.length > 0) &&
    !attachments.uploading.value &&
    !attachments.tooMany.value &&
    !comment.isPending.value,
)

const textarea = ref<HTMLTextAreaElement>()
const fileInput = ref<HTMLInputElement>()
const dragging = ref(false)

function pick(event: Event) {
  const input = event.target as HTMLInputElement
  attachments.add(input.files ?? [])
  input.value = ''
}

function drop(event: DragEvent) {
  dragging.value = false
  attachments.add(event.dataTransfer?.files ?? [])
}

function insert(text: string) {
  body.value = body.value.trim() === '' ? text : `${body.value.trimEnd()}\n\n${text}`
  textarea.value?.focus()
}

defineExpose({ insert })

function send() {
  if (!canSend.value) return
  comment.mutate(
    { body: body.value, internal: internal.value, attachmentIds: attachments.ids.value },
    {
      onSuccess: () => {
        body.value = ''
        attachments.clear()
      },
    },
  )
}
</script>

<template>
  <form
    :class="[
      cardClass,
      'overflow-hidden',
      internal ? 'border-amber-300 dark:border-amber-500/40' : '',
      dragging ? 'ring-2 ring-brand-400' : '',
    ]"
    @submit.prevent="send"
    @dragover.prevent="dragging = true"
    @dragleave="dragging = false"
    @drop.prevent="drop"
  >
    <div
      v-if="author === 'staff'"
      role="radiogroup"
      :aria-label="t('request.composer.reply')"
      class="flex border-b border-slate-200 text-sm dark:border-slate-800"
    >
      <button
        type="button"
        role="radio"
        :aria-checked="!internal"
        :class="[
          'px-4 py-2 transition',
          !internal ? 'font-semibold text-brand-700 dark:text-brand-100' : 'text-slate-500',
        ]"
        @click="internal = false"
      >
        {{ t('request.composer.reply') }}
      </button>
      <button
        type="button"
        role="radio"
        :aria-checked="internal"
        :class="[
          'px-4 py-2 transition',
          internal ? 'font-semibold text-amber-700 dark:text-amber-200' : 'text-slate-500',
        ]"
        @click="internal = true"
      >
        {{ t('request.composer.internalNote') }}
      </button>
    </div>
    <textarea
      ref="textarea"
      v-model="body"
      rows="4"
      :aria-label="internal ? t('request.composer.internalNote') : t('request.composer.reply')"
      :placeholder="
        author === 'reporter'
          ? t('request.composer.reporterPlaceholder')
          : internal
            ? t('request.composer.notePlaceholder')
            : t('request.composer.replyPlaceholder')
      "
      :class="[
        'block w-full resize-y border-0 px-4 py-3 text-sm outline-none',
        internal ? 'bg-amber-50 dark:bg-amber-500/10' : 'bg-transparent',
      ]"
      @keydown.meta.enter.prevent="send"
      @keydown.ctrl.enter.prevent="send"
    />
    <ul
      v-if="attachments.drafts.value.length > 0"
      :aria-label="t('request.composer.attachments')"
      class="flex flex-wrap gap-2 px-4 pb-3"
    >
      <li
        v-for="draft in attachments.drafts.value"
        :key="draft.key"
        :class="[
          'flex max-w-full items-center gap-2 rounded-lg border px-2.5 py-1 text-xs',
          draft.problem
            ? 'border-red-300 bg-red-50 text-red-700 dark:border-red-500/40 dark:bg-red-500/10 dark:text-red-200'
            : 'border-slate-200 bg-slate-50 dark:border-slate-700 dark:bg-slate-800',
        ]"
      >
        <span class="truncate font-medium">{{ draft.fileName }}</span>
        <span class="shrink-0 text-slate-500 dark:text-slate-400">
          {{
            draft.problem
              ? t(`request.composer.problem.${draft.problem}`)
              : draft.saved
                ? formatSize(draft.size)
                : t('request.composer.uploading')
          }}
        </span>
        <button
          type="button"
          class="shrink-0 rounded px-1 text-slate-500 hover:bg-slate-200 hover:text-slate-800 dark:hover:bg-slate-700"
          :aria-label="t('request.composer.removeAttachment', { name: draft.fileName })"
          @click="attachments.remove(draft.key)"
        >
          ×
        </button>
      </li>
    </ul>
    <div
      class="flex flex-wrap items-center justify-end gap-3 border-t border-slate-200 px-4 py-2.5 dark:border-slate-800"
    >
      <input ref="fileInput" type="file" multiple class="hidden" @change="pick" />
      <button
        type="button"
        class="mr-auto rounded-lg px-2 py-1 text-sm text-slate-600 hover:bg-slate-100 dark:text-slate-300 dark:hover:bg-slate-800"
        :title="t('request.composer.dropHint')"
        @click="fileInput?.click()"
      >
        📎 {{ t('request.composer.attach') }}
      </button>
      <p v-if="attachments.tooMany.value" role="alert" class="text-sm text-red-600">
        {{ t('request.composer.tooMany', { max: MAX_ATTACHMENTS_PER_COMMENT }) }}
      </p>
      <p v-if="comment.isError.value" role="alert" class="text-sm text-red-600">
        {{ t('request.composer.failed') }}
      </p>
      <button type="submit" :class="primaryButtonClass" :disabled="!canSend">
        {{
          comment.isPending.value
            ? t('request.composer.sending')
            : internal
              ? t('request.composer.saveNote')
              : t('request.composer.sendReply')
        }}
      </button>
    </div>
  </form>
</template>
