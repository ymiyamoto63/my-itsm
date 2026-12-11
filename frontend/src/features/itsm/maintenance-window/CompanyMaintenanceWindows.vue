<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { HttpError } from '@/shared/api/http'
import { inputClass, primaryButtonClass, secondaryButtonClass } from '@/shared/ui/classes'
import QueryState from '@/shared/ui/QueryState.vue'
import { notify } from '@/shared/ui/toast'
import {
  MAX_WINDOWS,
  shortTime,
  useCompanyMaintenanceWindows,
  useSaveCompanyMaintenanceWindows,
  weekDays,
  type MaintenanceWindow,
} from './api'

const props = defineProps<{ companyId: string }>()

const { t } = useI18n()
const saved = useCompanyMaintenanceWindows(() => props.companyId)
const save = useSaveCompanyMaintenanceWindows(() => props.companyId)

const rows = ref<MaintenanceWindow[]>([])

watch(
  () => saved.data.value?.windows,
  (windows) => {
    rows.value = (windows ?? []).map((window) => ({
      day: window.day,
      start: shortTime(window.start),
      end: shortTime(window.end),
    }))
  },
  { immediate: true },
)

const ready = computed(() =>
  rows.value.every((row) => row.start !== '' && row.end !== '' && row.start !== row.end),
)

const error = computed(() => {
  const failure = save.error.value
  if (failure === null) return null
  return failure instanceof HttpError && failure.detail !== undefined
    ? failure.detail
    : t('maintenanceWindow.failed')
})

function addRow() {
  rows.value.push({ day: 'SATURDAY', start: '22:00', end: '06:00' })
}

function removeRow(index: number) {
  rows.value.splice(index, 1)
}

function submit() {
  if (!ready.value) return
  save.mutate(rows.value, {
    onSuccess: () => {
      notify(t('maintenanceWindow.saved'))
    },
  })
}
</script>

<template>
  <section class="space-y-3" :aria-label="t('maintenanceWindow.title')">
    <h2 class="text-base font-semibold">{{ t('maintenanceWindow.title') }}</h2>
    <p class="text-sm text-muted">{{ t('maintenanceWindow.lead') }}</p>
    <p v-if="error" role="alert" class="text-sm text-danger">{{ error }}</p>
    <QueryState :queries="[saved]">
      <form class="space-y-3" @submit.prevent="submit">
        <p v-if="rows.length === 0" class="text-sm text-muted">{{ t('maintenanceWindow.none') }}</p>
        <fieldset
          v-for="(row, index) in rows"
          :key="index"
          class="flex flex-wrap items-end gap-2"
          :aria-label="`${t('maintenanceWindow.title')} ${String(index + 1)}`"
        >
          <label class="space-y-1 text-xs font-medium">
            <span class="block">{{ t('maintenanceWindow.day') }}</span>
            <select v-model="row.day" :class="inputClass">
              <option v-for="day in weekDays" :key="day" :value="day">
                {{ t(`maintenanceWindow.days.${day}`) }}
              </option>
            </select>
          </label>
          <label class="space-y-1 text-xs font-medium">
            <span class="block">{{ t('maintenanceWindow.start') }}</span>
            <input v-model="row.start" type="time" :class="inputClass" />
          </label>
          <label class="space-y-1 text-xs font-medium">
            <span class="block">{{ t('maintenanceWindow.end') }}</span>
            <input v-model="row.end" type="time" :class="inputClass" />
          </label>
          <button type="button" :class="secondaryButtonClass" @click="removeRow(index)">
            {{ t('maintenanceWindow.remove') }}
          </button>
        </fieldset>
        <div class="flex flex-wrap gap-2">
          <button
            type="button"
            :class="secondaryButtonClass"
            :disabled="rows.length >= MAX_WINDOWS"
            @click="addRow"
          >
            {{ t('maintenanceWindow.add') }}
          </button>
          <button
            type="submit"
            :class="primaryButtonClass"
            :disabled="!ready || save.isPending.value"
          >
            {{ t('maintenanceWindow.save') }}
          </button>
        </div>
      </form>
    </QueryState>
  </section>
</template>
