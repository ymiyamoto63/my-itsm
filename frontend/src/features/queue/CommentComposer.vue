<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { useComment } from '@/features/request'
import { cardClass, primaryButtonClass } from '@/shared/ui/classes'

const props = defineProps<{ requestKey: string }>()

const { t } = useI18n()
const comment = useComment(() => props.requestKey)
const internal = ref(false)
const body = ref('')
const canSend = computed(() => body.value.trim() !== '' && !comment.isPending.value)

function send() {
  if (!canSend.value) return
  comment.mutate(
    { body: body.value, internal: internal.value },
    {
      onSuccess: () => {
        body.value = ''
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
    ]"
    @submit.prevent="send"
  >
    <div
      role="radiogroup"
      :aria-label="t('queue.reply')"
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
        {{ t('queue.reply') }}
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
        {{ t('queue.internalNote') }}
      </button>
    </div>
    <textarea
      v-model="body"
      rows="4"
      :aria-label="internal ? t('queue.internalNote') : t('queue.reply')"
      :placeholder="internal ? t('queue.notePlaceholder') : t('queue.replyPlaceholder')"
      :class="[
        'block w-full resize-y border-0 px-4 py-3 text-sm outline-none',
        internal ? 'bg-amber-50 dark:bg-amber-500/10' : 'bg-transparent',
      ]"
      @keydown.meta.enter.prevent="send"
      @keydown.ctrl.enter.prevent="send"
    />
    <div
      class="flex items-center justify-end gap-3 border-t border-slate-200 px-4 py-2.5 dark:border-slate-800"
    >
      <p v-if="comment.isError.value" role="alert" class="text-sm text-red-600">
        {{ t('queue.commentFailed') }}
      </p>
      <button type="submit" :class="primaryButtonClass" :disabled="!canSend">
        {{
          comment.isPending.value
            ? t('queue.sending')
            : internal
              ? t('queue.saveNote')
              : t('queue.sendReply')
        }}
      </button>
    </div>
  </form>
</template>
