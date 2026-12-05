<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { secondaryButtonClass } from '@/shared/ui/classes'
import { useRateArticle } from './api'

const props = defineProps<{ supportDeskKey: string; articleId: string }>()
const emit = defineEmits<{ rated: [helpful: boolean] }>()

const { t } = useI18n()
const rate = useRateArticle(() => props.supportDeskKey)

function answer(helpful: boolean) {
  rate.mutate(
    { id: props.articleId, helpful },
    {
      onSuccess: () => {
        emit('rated', helpful)
      },
    },
  )
}
</script>

<template>
  <div class="flex flex-wrap items-center gap-2 text-sm">
    <slot>
      <span class="mr-1">{{ t('knowledge.feedback.question') }}</span>
    </slot>
    <button
      type="button"
      :class="secondaryButtonClass"
      :disabled="rate.isPending.value"
      @click="answer(true)"
    >
      <slot name="yes">{{ t('knowledge.feedback.yes') }}</slot>
    </button>
    <button
      type="button"
      :class="secondaryButtonClass"
      :disabled="rate.isPending.value"
      @click="answer(false)"
    >
      <slot name="no">{{ t('knowledge.feedback.no') }}</slot>
    </button>
    <p v-if="rate.isError.value" role="alert" class="w-full text-red-600">
      {{ t('common.saveFailed') }}
    </p>
  </div>
</template>
