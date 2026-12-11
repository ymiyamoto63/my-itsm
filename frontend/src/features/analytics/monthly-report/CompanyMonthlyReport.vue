<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { HttpError } from '@/shared/api/http'
import { inputClass, primaryButtonClass, secondaryButtonClass } from '@/shared/ui/classes'
import { confirmAction } from '@/shared/ui/confirm'
import QueryState from '@/shared/ui/QueryState.vue'
import { notify } from '@/shared/ui/toast'
import { useMonthlyReport, useSaveMonthlyReport, useStopMonthlyReport } from './api'

const props = defineProps<{ companyId: string; companyName: string }>()

const { t } = useI18n()
const setting = useMonthlyReport(() => props.companyId)
const save = useSaveMonthlyReport(() => props.companyId)
const stop = useStopMonthlyReport(() => props.companyId)

const days = Array.from({ length: 28 }, (_, index) => index + 1)
const sendDay = ref(1)
const recipientIds = ref<string[]>([])

watch(
  () => setting.data.value?.schedule,
  (schedule) => {
    sendDay.value = schedule?.sendDay ?? 1
    recipientIds.value = schedule?.recipients.map((recipient) => recipient.id) ?? []
  },
  { immediate: true },
)

const summary = computed(() => {
  const schedule = setting.data.value?.schedule
  if (schedule === null || schedule === undefined) return t('monthlyReport.off')
  return t('monthlyReport.on', {
    day: schedule.sendDay,
    names: schedule.recipients.map((recipient) => recipient.displayName).join('、'),
  })
})

const error = computed(() => {
  const failure = save.error.value ?? stop.error.value
  if (failure === null) return null
  return failure instanceof HttpError && failure.detail !== undefined
    ? failure.detail
    : t('monthlyReport.failed')
})

function submit() {
  save.mutate(
    { sendDay: sendDay.value, recipientIds: recipientIds.value },
    {
      onSuccess: () => {
        notify(t('monthlyReport.saved'))
      },
    },
  )
}

async function stopSending() {
  const confirmed = await confirmAction({
    message: t('monthlyReport.stopConfirm', { name: props.companyName }),
    action: t('monthlyReport.stop'),
    destructive: true,
  })
  if (!confirmed) return
  stop.mutate(undefined)
}
</script>

<template>
  <section class="space-y-3" :aria-label="t('monthlyReport.title')">
    <h2 class="text-base font-semibold">{{ t('monthlyReport.title') }}</h2>
    <p class="text-sm text-muted">{{ t('monthlyReport.lead') }}</p>
    <p v-if="error" role="alert" class="text-sm text-danger">{{ error }}</p>
    <QueryState :queries="[setting]">
      <p class="text-sm">{{ summary }}</p>
      <p v-if="setting.data.value?.candidates.length === 0" class="text-sm text-muted">
        {{ t('monthlyReport.noCandidates') }}
      </p>
      <form v-else class="space-y-3" @submit.prevent="submit">
        <div class="max-w-48 space-y-1.5">
          <label for="monthly-report-day" class="block text-sm font-medium">
            {{ t('monthlyReport.sendDay') }}
          </label>
          <select id="monthly-report-day" v-model.number="sendDay" :class="inputClass">
            <option v-for="day in days" :key="day" :value="day">
              {{ t('monthlyReport.day', { day }) }}
            </option>
          </select>
        </div>
        <fieldset class="space-y-1">
          <legend class="text-sm font-medium">{{ t('monthlyReport.recipients') }}</legend>
          <label
            v-for="candidate in setting.data.value?.candidates"
            :key="candidate.id"
            class="flex items-center gap-2 text-sm"
          >
            <input v-model="recipientIds" type="checkbox" :value="candidate.id" />
            {{ candidate.displayName }}
          </label>
        </fieldset>
        <div class="flex flex-wrap gap-2">
          <button
            type="submit"
            :class="primaryButtonClass"
            :disabled="recipientIds.length === 0 || save.isPending.value"
          >
            {{ t('monthlyReport.save') }}
          </button>
          <button
            v-if="setting.data.value?.schedule"
            type="button"
            :class="[secondaryButtonClass, 'text-danger']"
            :disabled="stop.isPending.value"
            @click="stopSending"
          >
            {{ t('monthlyReport.stop') }}
          </button>
        </div>
      </form>
    </QueryState>
  </section>
</template>
