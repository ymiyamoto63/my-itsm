<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { HttpError } from '@/shared/api/http'
import { cardClass, inputClass, primaryButtonClass, quietButtonClass } from '@/shared/ui/classes'
import { useSaveCustomerNotice, type CustomerNotice } from './customer-notice-api'
import { renderPreview, sampleValues, unknownPlaceholders } from './notice-preview'

const props = defineProps<{ supportDeskKey: string; notice: CustomerNotice }>()

const { t } = useI18n()
const save = useSaveCustomerNotice(() => props.supportDeskKey)
const enabled = ref(true)
const subject = ref('')
const body = ref('')

watch(
  () => props.notice,
  (loaded) => {
    enabled.value = loaded.enabled
    subject.value = loaded.subject
    body.value = loaded.body
  },
  { immediate: true },
)

const dirty = computed(
  () =>
    enabled.value !== props.notice.enabled ||
    subject.value !== props.notice.subject ||
    body.value !== props.notice.body,
)
const unknown = computed(() =>
  unknownPlaceholders(`${subject.value}\n${body.value}`, props.notice.placeholders),
)
const canSave = computed(
  () =>
    dirty.value &&
    subject.value.trim() !== '' &&
    body.value.trim() !== '' &&
    unknown.value.length === 0 &&
    !save.isPending.value,
)
const previewSubject = computed(
  () => `[${sampleValues.key ?? ''}] ${renderPreview(subject.value.trim(), sampleValues)}`,
)
const previewBody = computed(() => renderPreview(body.value, sampleValues))
const saveError = computed(() => {
  const error = save.error.value
  if (error === null) return null
  return error instanceof HttpError && error.detail !== undefined
    ? error.detail
    : t('common.saveFailed')
})

function submit() {
  save.mutate({
    event: props.notice.event,
    input: { enabled: enabled.value, subject: subject.value, body: body.value },
  })
}

function reset() {
  save.mutate({ event: props.notice.event, input: null })
}
</script>

<template>
  <form
    :class="[cardClass, 'space-y-4 p-5']"
    :aria-label="t(`supportDeskAdmin.notices.events.${notice.event}.title`)"
    @submit.prevent="submit"
  >
    <div class="flex flex-wrap items-start justify-between gap-3">
      <div>
        <h3 class="text-sm font-semibold">
          {{ t(`supportDeskAdmin.notices.events.${notice.event}.title`) }}
        </h3>
        <p class="mt-1 text-xs text-slate-500 dark:text-slate-400">
          {{ t(`supportDeskAdmin.notices.events.${notice.event}.when`) }}
        </p>
      </div>
      <label class="flex items-center gap-2 text-sm font-medium">
        <input v-model="enabled" type="checkbox" class="size-4" />
        {{ t('supportDeskAdmin.notices.enabled') }}
      </label>
    </div>

    <div v-if="enabled" class="grid gap-4 lg:grid-cols-2">
      <div class="space-y-3">
        <div class="space-y-1.5">
          <label :for="`subject-${notice.event}`" class="block text-sm font-medium">
            {{ t('supportDeskAdmin.notices.subject') }}
          </label>
          <input :id="`subject-${notice.event}`" v-model="subject" :class="inputClass" />
        </div>
        <div class="space-y-1.5">
          <label :for="`body-${notice.event}`" class="block text-sm font-medium">
            {{ t('supportDeskAdmin.notices.body') }}
          </label>
          <textarea
            :id="`body-${notice.event}`"
            v-model="body"
            rows="9"
            :class="[inputClass, 'font-mono text-xs']"
          />
        </div>
        <p class="text-xs text-slate-500 dark:text-slate-400">
          {{ t('supportDeskAdmin.notices.placeholders') }}
          <code
            v-for="name in notice.placeholders"
            :key="name"
            class="mr-1 rounded bg-slate-100 px-1 py-0.5 dark:bg-slate-800"
            :title="t(`supportDeskAdmin.notices.placeholder.${name}`)"
            >{{ `\{\{${name}\}\}` }}</code
          >
        </p>
        <p v-if="unknown.length > 0" role="alert" class="text-sm text-red-600 dark:text-red-400">
          {{ t('supportDeskAdmin.notices.unknown', { names: unknown.join(', ') }) }}
        </p>
      </div>
      <div class="space-y-1.5">
        <p class="text-sm font-medium">{{ t('supportDeskAdmin.notices.preview') }}</p>
        <div
          :aria-label="t('supportDeskAdmin.notices.preview')"
          role="figure"
          class="rounded-lg bg-slate-50 p-3 text-sm ring-1 ring-slate-200 dark:bg-slate-950 dark:ring-slate-800"
        >
          <p class="font-semibold">{{ previewSubject }}</p>
          <p class="mt-2 whitespace-pre-wrap">{{ previewBody }}</p>
        </div>
      </div>
    </div>
    <p v-else class="text-sm text-slate-500 dark:text-slate-400">
      {{ t('supportDeskAdmin.notices.off') }}
    </p>

    <div class="flex flex-wrap items-center gap-3">
      <button type="submit" :class="primaryButtonClass" :disabled="!canSave">
        {{ save.isPending.value ? t('common.saving') : t('common.save') }}
      </button>
      <button
        v-if="notice.customized"
        type="button"
        :class="quietButtonClass"
        :disabled="save.isPending.value"
        @click="reset"
      >
        {{ t('supportDeskAdmin.notices.reset') }}
      </button>
      <span v-if="dirty" class="text-sm text-amber-700 dark:text-amber-400">
        {{ t('common.unsaved') }}
      </span>
      <span
        v-else-if="save.isSuccess.value"
        role="status"
        class="text-sm text-emerald-700 dark:text-emerald-400"
      >
        {{ t('supportDeskAdmin.notices.saved') }}
      </span>
      <p v-if="saveError" role="alert" class="w-full text-sm text-red-600 dark:text-red-400">
        {{ saveError }}
      </p>
    </div>
  </form>
</template>
