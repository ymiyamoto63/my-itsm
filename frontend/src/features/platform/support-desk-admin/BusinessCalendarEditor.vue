<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { HttpError } from '@/shared/api/http'
import {
  cardClass,
  inputClass,
  primaryButtonClass,
  quietButtonClass,
  secondaryButtonClass,
} from '@/shared/ui/classes'
import QueryState from '@/shared/ui/QueryState.vue'
import { useBusinessCalendar, useSaveBusinessCalendar } from '@/features/platform/support-desk'
import {
  draftFrom,
  newHoliday,
  problemsOf,
  timeZonesIncluding,
  toInput,
  type BusinessCalendarDraft,
} from './business-calendar-draft'

const props = defineProps<{ supportDeskKey: string }>()

const { t } = useI18n()
const calendar = useBusinessCalendar(() => props.supportDeskKey)
const save = useSaveBusinessCalendar(() => props.supportDeskKey)

const draft = ref<BusinessCalendarDraft | null>(null)
const baseline = ref('')

watch(
  () => calendar.data.value,
  (current) => {
    if (current === undefined) return
    draft.value = draftFrom(current)
    baseline.value = JSON.stringify(toInput(draft.value))
  },
  { immediate: true },
)

const timeZones = computed(() => timeZonesIncluding(draft.value?.timeZone ?? ''))
const dirty = computed(
  () => draft.value !== null && JSON.stringify(toInput(draft.value)) !== baseline.value,
)
const problems = computed(() => (draft.value === null ? [] : problemsOf(draft.value)))
const canSave = computed(() => dirty.value && problems.value.length === 0 && !save.isPending.value)
const saveError = computed(() => {
  const error = save.error.value
  if (error === null) return null
  return error instanceof HttpError && error.detail !== undefined
    ? error.detail
    : t('common.saveFailed')
})

function submit() {
  if (draft.value === null) return
  save.mutate(toInput(draft.value))
}
</script>

<template>
  <QueryState :queries="[calendar]">
    <form v-if="draft" class="max-w-3xl space-y-6" @submit.prevent="submit">
      <div :class="[cardClass, 'space-y-1.5 p-5']">
        <label for="calendar-zone" class="block text-sm font-medium">
          {{ t('supportDeskAdmin.calendar.timeZone') }}
        </label>
        <div class="sm:max-w-xs">
          <select id="calendar-zone" v-model="draft.timeZone" :class="inputClass">
            <option v-for="zone in timeZones" :key="zone" :value="zone">{{ zone }}</option>
          </select>
        </div>
        <p class="text-sm text-slate-500 dark:text-slate-400">
          {{ t('supportDeskAdmin.calendar.lead') }}
        </p>
      </div>

      <fieldset :class="[cardClass, 'p-5']">
        <legend class="sr-only">{{ t('supportDeskAdmin.calendar.workingHours') }}</legend>
        <h3 class="font-semibold">{{ t('supportDeskAdmin.calendar.workingHours') }}</h3>
        <ul class="mt-4 divide-y divide-slate-100 dark:divide-slate-800">
          <li
            v-for="day in draft.days"
            :key="day.day"
            data-test="working-day"
            class="flex flex-wrap items-center gap-3 py-2"
          >
            <label class="inline-flex w-28 items-center gap-2 text-sm font-medium">
              <input
                v-model="day.open"
                type="checkbox"
                class="size-4 rounded border-slate-300 accent-brand-600"
              />
              {{ t(`supportDeskAdmin.calendar.days.${day.day}`) }}
            </label>
            <template v-if="day.open">
              <div class="w-32">
                <input
                  v-model="day.start"
                  type="time"
                  :aria-label="t('supportDeskAdmin.calendar.start')"
                  :class="inputClass"
                />
              </div>
              <span class="text-slate-400">〜</span>
              <div class="w-32">
                <input
                  v-model="day.end"
                  type="time"
                  :aria-label="t('supportDeskAdmin.calendar.end')"
                  :class="inputClass"
                />
              </div>
            </template>
            <span v-else class="text-sm text-slate-500 dark:text-slate-400">
              {{ t('supportDeskAdmin.calendar.closed') }}
            </span>
          </li>
        </ul>
      </fieldset>

      <div :class="[cardClass, 'p-5']">
        <div class="flex items-start justify-between gap-4">
          <div>
            <h3 class="font-semibold">{{ t('supportDeskAdmin.calendar.holidays') }}</h3>
            <p class="mt-1 text-sm text-slate-500 dark:text-slate-400">
              {{ t('supportDeskAdmin.calendar.holidaysLead') }}
            </p>
          </div>
          <button
            type="button"
            :class="[secondaryButtonClass, 'shrink-0']"
            @click="draft.holidays.push(newHoliday())"
          >
            {{ t('supportDeskAdmin.calendar.addHoliday') }}
          </button>
        </div>
        <ul class="mt-4 space-y-2">
          <li
            v-for="(holiday, index) in draft.holidays"
            :key="holiday.clientId"
            data-test="holiday"
            class="flex flex-wrap items-center gap-2"
          >
            <div class="w-44">
              <input
                v-model="holiday.date"
                type="date"
                :aria-label="t('supportDeskAdmin.calendar.holidayDate')"
                :class="inputClass"
              />
            </div>
            <div class="min-w-40 flex-1">
              <input
                v-model="holiday.name"
                :aria-label="t('supportDeskAdmin.calendar.holidayName')"
                :placeholder="t('supportDeskAdmin.calendar.holidayName')"
                :class="inputClass"
              />
            </div>
            <button
              type="button"
              :class="[quietButtonClass, 'text-red-600 dark:text-red-400']"
              @click="draft.holidays.splice(index, 1)"
            >
              {{ t('supportDeskAdmin.calendar.removeHoliday') }}
            </button>
          </li>
        </ul>
      </div>

      <div class="flex flex-wrap items-center gap-3">
        <button type="submit" :class="primaryButtonClass" :disabled="!canSave">
          {{ save.isPending.value ? t('common.saving') : t('common.save') }}
        </button>
        <span v-if="dirty" class="text-sm text-amber-700 dark:text-amber-400">
          {{ t('common.unsaved') }}
        </span>
        <span
          v-else-if="save.isSuccess.value"
          role="status"
          class="text-sm text-emerald-700 dark:text-emerald-400"
        >
          {{ t('supportDeskAdmin.calendar.saved') }}
        </span>
        <ul
          v-if="dirty && problems.length > 0"
          class="w-full text-sm text-red-600 dark:text-red-400"
        >
          <li v-for="problem in problems" :key="problem">
            {{ t(`supportDeskAdmin.calendar.problems.${problem}`) }}
          </li>
        </ul>
        <p v-if="saveError" role="alert" class="w-full text-sm text-red-600 dark:text-red-400">
          {{ saveError }}
        </p>
      </div>
    </form>
  </QueryState>
</template>
