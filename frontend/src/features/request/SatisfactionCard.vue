<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { cardClass, inputClass, primaryButtonClass } from '@/shared/ui/classes'
import { useRate, useSatisfaction } from './api'
import { formatDateTime } from './format'

const props = defineProps<{ requestKey: string; canRate: boolean }>()

const { t } = useI18n()
const satisfaction = useSatisfaction(() => props.requestKey)
const rate = useRate(() => props.requestKey)
const levels = [1, 2, 3, 4, 5] as const
const chosen = ref<number | null>(null)
const comment = ref('')
const justSaved = ref(false)

watch(
  () => satisfaction.data.value,
  (current) => {
    chosen.value = current?.rating ?? null
    comment.value = current?.comment ?? ''
  },
  { immediate: true },
)

const shown = computed(() => chosen.value ?? satisfaction.data.value?.rating ?? 0)

function send() {
  if (chosen.value === null) {
    return
  }
  justSaved.value = false
  rate.mutate(
    { rating: chosen.value, comment: comment.value },
    {
      onSuccess: () => {
        justSaved.value = true
      },
    },
  )
}
</script>

<template>
  <section :class="[cardClass, 'space-y-3 p-5']" :aria-label="t('request.satisfaction.title')">
    <h2 class="text-sm font-semibold">{{ t('request.satisfaction.title') }}</h2>
    <template v-if="canRate">
      <p class="text-sm text-slate-600 dark:text-slate-300">{{ t('request.satisfaction.ask') }}</p>
      <div
        role="radiogroup"
        :aria-label="t('request.satisfaction.title')"
        class="flex flex-wrap items-center gap-1"
      >
        <button
          v-for="level in levels"
          :key="level"
          type="button"
          role="radio"
          :aria-checked="chosen === level"
          :aria-label="t(`request.satisfaction.label.${String(level)}`)"
          :title="t(`request.satisfaction.label.${String(level)}`)"
          class="rounded-md px-1 text-2xl leading-none transition hover:scale-110"
          :class="level <= shown ? 'text-amber-400' : 'text-slate-300 dark:text-slate-600'"
          @click="chosen = level"
        >
          ★
        </button>
        <span v-if="chosen !== null" class="ml-2 text-sm text-slate-600 dark:text-slate-300">
          {{ t(`request.satisfaction.label.${String(chosen)}`) }}
        </span>
      </div>
      <label class="block text-sm">
        <span class="text-slate-600 dark:text-slate-300">{{
          t('request.satisfaction.comment')
        }}</span>
        <textarea
          v-model="comment"
          rows="2"
          maxlength="1000"
          :placeholder="t('request.satisfaction.commentPlaceholder')"
          :class="[inputClass, 'mt-1']"
        />
      </label>
      <div class="flex flex-wrap items-center justify-end gap-3">
        <p v-if="justSaved" role="status" class="text-sm text-emerald-700 dark:text-emerald-300">
          {{ t('request.satisfaction.saved') }}
        </p>
        <p v-if="rate.isError.value" role="alert" class="text-sm text-red-600">
          {{ t('request.satisfaction.failed') }}
        </p>
        <button
          type="button"
          :class="primaryButtonClass"
          :disabled="chosen === null || rate.isPending.value"
          @click="send"
        >
          {{
            satisfaction.data.value
              ? t('request.satisfaction.update')
              : t('request.satisfaction.send')
          }}
        </button>
      </div>
    </template>
    <template v-else-if="satisfaction.data.value">
      <p class="flex items-center gap-2">
        <span class="text-xl text-amber-400" aria-hidden="true">
          {{ '★'.repeat(satisfaction.data.value.rating)
          }}<span class="text-slate-300 dark:text-slate-600">{{
            '★'.repeat(5 - satisfaction.data.value.rating)
          }}</span>
        </span>
        <span class="text-sm font-medium">
          {{ t(`request.satisfaction.label.${String(satisfaction.data.value.rating)}`) }}
        </span>
      </p>
      <p v-if="satisfaction.data.value.comment" class="text-sm whitespace-pre-wrap">
        {{ satisfaction.data.value.comment }}
      </p>
      <p class="text-xs text-slate-500 dark:text-slate-400">
        {{
          t('request.satisfaction.ratedAt', { at: formatDateTime(satisfaction.data.value.ratedAt) })
        }}
      </p>
    </template>
    <p v-else-if="satisfaction.isSuccess.value" class="text-sm text-slate-500 dark:text-slate-400">
      {{ t('request.satisfaction.none') }}
    </p>
  </section>
</template>
