<script setup lang="ts">
import { computed, ref, useId } from 'vue'
import { useI18n } from 'vue-i18n'
import { cardClass, primaryButtonClass } from '@/shared/ui/classes'
import { HttpError } from '@/shared/api/http'
import { useStoredDraft } from '@/shared/ui/stored-draft'
import { useComment, type CommentAuthor } from './api'
import AttachButton from './AttachButton.vue'
import AttachmentDraftList from './AttachmentDraftList.vue'
import { useAttachmentDrafts } from './attachments'
import MentionMenu from './MentionMenu.vue'
import { insertMention, mentionedIds, type Mentionable } from './mentions'

const props = defineProps<{
  requestKey: string
  author: CommentAuthor
  needsApproval?: boolean
  notesOnly?: boolean
}>()

const { t } = useI18n()
const comment = useComment(() => props.requestKey, props.author)
const internal = ref(props.notesOnly)
const body = useStoredDraft(() => `reply.${props.author}.${props.requestKey}`)
const attachments = useAttachmentDrafts()
const canSend = computed(
  () =>
    (body.value.trim() !== '' || attachments.ids.value.length > 0) &&
    attachments.ready.value &&
    !comment.isPending.value,
)

const awaitsApproval = computed(() => props.needsApproval && !internal.value)
const lacksApprover = computed(
  () => comment.error.value instanceof HttpError && comment.error.value.status === 409,
)

const textarea = ref<HTMLTextAreaElement>()
const mentionMenu = ref<InstanceType<typeof MentionMenu>>()
const mentionList = useId()
const caret = ref(0)
const chosen = ref<Mentionable[]>([])
const textBeforeCaret = computed(() => body.value.slice(0, caret.value))

function trackCaret() {
  caret.value = textarea.value?.selectionStart ?? body.value.length
}

function mention(person: Mentionable) {
  const next = insertMention(body.value, caret.value, person)
  body.value = next.body
  chosen.value = [...chosen.value, person]
  caret.value = next.caret
  const field = textarea.value
  if (field) {
    field.value = next.body
    field.focus()
    field.setSelectionRange(next.caret, next.caret)
  }
}

function keydown(event: KeyboardEvent) {
  if (event.key === 'Enter' && (event.metaKey || event.ctrlKey)) {
    event.preventDefault()
    send()
    return
  }
  steerMention(event)
}

function steerMention(event: KeyboardEvent) {
  const menu = mentionMenu.value
  if (!menu?.open) return
  const steps: Record<string, () => void> = {
    ArrowDown: () => {
      menu.move(1)
    },
    ArrowUp: () => {
      menu.move(-1)
    },
    Enter: () => {
      menu.choose()
    },
    Tab: () => {
      menu.choose()
    },
    Escape: () => {
      menu.dismiss()
    },
  }
  const step = steps[event.key]
  if (step === undefined || event.isComposing) return
  event.preventDefault()
  step()
}
const dragging = ref(false)

function drop(event: DragEvent) {
  dragging.value = false
  attachments.addDropped(event)
}

function insert(text: string) {
  body.value = body.value.trim() === '' ? text : `${body.value.trimEnd()}\n\n${text}`
  textarea.value?.focus()
}

defineExpose({ insert })

function send() {
  if (!canSend.value) return
  const sentBody = body.value
  const sentAttachments = attachments.drafts.value
  comment.mutate(
    {
      body: sentBody,
      internal: internal.value,
      attachmentIds: attachments.ids.value,
      mentionIds: props.author === 'staff' ? mentionedIds(sentBody, chosen.value) : [],
    },
    {
      onSuccess: () => {
        if (body.value === sentBody) {
          body.value = ''
          chosen.value = []
        }
        attachments.removeSent(sentAttachments)
      },
    },
  )
}
</script>

<template>
  <form
    :class="[
      cardClass,
      'overflow-hidden focus-within:border-primary focus-within:ring-3 focus-within:ring-primary/20',
      internal ? 'border-warning-line' : '',
      dragging ? 'ring-2 ring-primary' : '',
    ]"
    @submit.prevent="send"
    @paste="attachments.addPasted"
  >
    <div
      role="presentation"
      @dragover.prevent="dragging = true"
      @dragleave="dragging = false"
      @drop.prevent="drop"
    >
      <div
        v-if="author === 'staff' && !notesOnly"
        role="radiogroup"
        :aria-label="t('request.composer.reply')"
        class="flex border-b border-line text-sm"
      >
        <button
          type="button"
          role="radio"
          :aria-checked="!internal"
          :class="[
            'px-4 py-2 transition',
            !internal ? 'font-semibold text-primary-strong' : 'text-muted',
          ]"
          @click="internal = false"
        >
          {{ t('request.composer.reply') }}
        </button>
        <button
          type="button"
          role="radio"
          :aria-checked="internal"
          :class="['px-4 py-2 transition', internal ? 'font-semibold text-warning' : 'text-muted']"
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
          internal ? 'bg-warning-soft' : 'bg-transparent',
        ]"
        :aria-controls="mentionMenu?.open ? mentionList : undefined"
        @keydown="keydown"
        @input="trackCaret"
        @click="trackCaret"
        @keyup.left="trackCaret"
        @keyup.right="trackCaret"
      />
      <MentionMenu
        v-if="author === 'staff'"
        ref="mentionMenu"
        :text-before-caret="textBeforeCaret"
        :list-id="mentionList"
        @pick="mention"
      />
      <AttachmentDraftList :attachments="attachments" class="px-4 pb-3" />
      <p v-if="awaitsApproval" class="px-4 pb-3 text-xs text-warning-strong">
        {{ t('request.composer.approvalNote') }}
      </p>
      <div class="flex flex-wrap items-center justify-end gap-3 border-t border-line px-4 py-2.5">
        <AttachButton :attachments="attachments" />
        <span class="mr-auto text-xs text-muted" data-test="draft-note">
          {{ body.trim() === '' ? '' : t('request.composer.draftKept') }}
        </span>
        <p v-if="comment.isError.value" role="alert" class="text-sm text-danger">
          {{ lacksApprover ? t('request.composer.noApprover') : t('request.composer.failed') }}
        </p>
        <button type="submit" :class="primaryButtonClass" :disabled="!canSend">
          {{
            comment.isPending.value
              ? t('request.composer.sending')
              : internal
                ? t('request.composer.saveNote')
                : awaitsApproval
                  ? t('request.composer.askApproval')
                  : t('request.composer.sendReply')
          }}
        </button>
      </div>
    </div>
  </form>
</template>
