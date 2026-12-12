<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRequestTypes } from '@/features/platform/it-service'
import { useCustomers } from '@/features/service-desk/on-behalf'
import { formatDateTime, priorities, useStaff } from '@/features/service-desk/request'
import { HttpError } from '@/shared/api/http'
import QueryState from '@/shared/ui/QueryState.vue'
import {
  cardClass,
  inputClass,
  primaryButtonClass,
  quietButtonClass,
  secondaryButtonClass,
} from '@/shared/ui/classes'
import { confirmAction } from '@/shared/ui/confirm'
import { notify } from '@/shared/ui/toast'
import {
  DETAILS_LIMIT,
  MAX_INTERVAL_MONTHS,
  MAX_RECURRING_WORKS,
  SUMMARY_LIMIT,
  frequencies,
  holidayPolicies,
  useAddRecurringWork,
  useChangeRecurringWork,
  useRecurringWorks,
  useRemoveRecurringWork,
  weekdays,
  type RecurringWork,
} from './recurring-work-api'
import { bodyOf, draftOf, emptyDraft, type RecurringWorkDraft } from './recurring-work-draft'

const props = defineProps<{ itServiceKey: string }>()

const { t } = useI18n()
const works = useRecurringWorks(() => props.itServiceKey)
const requestTypes = useRequestTypes(() => props.itServiceKey)
const staff = useStaff()
const add = useAddRecurringWork(() => props.itServiceKey)
const change = useChangeRecurringWork(() => props.itServiceKey)
const removal = useRemoveRecurringWork(() => props.itServiceKey)

const now = new Date()
const today = [
  now.getFullYear(),
  String(now.getMonth() + 1).padStart(2, '0'),
  String(now.getDate()).padStart(2, '0'),
].join('-')

const editing = ref<string | null>(null)
const open = ref(false)
const draft = ref<RecurringWorkDraft>(emptyDraft(today))
const customerText = ref('')
const customers = useCustomers(customerText)
const editedReporter = ref<{ id: string; displayName: string } | null>(null)
const monthDays = Array.from({ length: 31 }, (_, index) => index + 1)
const intervals = Array.from({ length: MAX_INTERVAL_MONTHS }, (_, index) => index + 1)
const full = computed(() => (works.data.value?.length ?? 0) >= MAX_RECURRING_WORKS)
const pending = computed(() => add.isPending.value || change.isPending.value)
const failure = computed(() => {
  const error = add.error.value ?? change.error.value ?? removal.error.value
  if (error === null) return null
  return error instanceof HttpError && error.detail !== undefined
    ? error.detail
    : t('itServiceAdmin.recurringWork.failed')
})
const reporters = computed(() => {
  const found = new Map<string, string>()
  if (editedReporter.value !== null) {
    found.set(editedReporter.value.id, editedReporter.value.displayName)
  }
  for (const person of staff.data.value ?? []) found.set(person.id, person.displayName)
  for (const customer of customers.data.value ?? []) {
    found.set(customer.id, `${customer.displayName} (${customer.email})`)
  }
  return [...found].map(([id, label]) => ({ id, label }))
})
const ready = computed(
  () =>
    draft.value.requestTypeId !== '' &&
    draft.value.summary.trim() !== '' &&
    draft.value.reporterId !== '' &&
    draft.value.time !== '' &&
    draft.value.startsOn !== '',
)

function typeName(work: RecurringWork) {
  return requestTypes.data.value?.find((type) => type.id === work.requestTypeId)?.name ?? ''
}

function when(work: RecurringWork) {
  const time = work.time.slice(0, 5)
  const holidays = t(`itServiceAdmin.recurringWork.holidayPolicies.${work.holidayPolicy}`)
  switch (work.frequency) {
    case 'DAILY':
      return t('itServiceAdmin.recurringWork.daily', { time, holidays })
    case 'WEEKLY':
      return t('itServiceAdmin.recurringWork.weekly', {
        day: t(`itServiceAdmin.recurringWork.weekdays.${work.weekday ?? 'MONDAY'}`),
        time,
        holidays,
      })
    case 'MONTHLY':
      return t('itServiceAdmin.recurringWork.monthly', {
        every:
          work.intervalMonths === 1
            ? t('itServiceAdmin.recurringWork.everyMonth')
            : t('itServiceAdmin.recurringWork.everyMonths', { count: work.intervalMonths }),
        day:
          work.monthDay === 31
            ? t('itServiceAdmin.recurringWork.lastDay')
            : t('itServiceAdmin.recurringWork.day', { day: work.monthDay ?? 1 }),
        time,
        holidays,
      })
  }
  return ''
}

function reset() {
  add.reset()
  change.reset()
  removal.reset()
}

function startAdding() {
  reset()
  editing.value = null
  editedReporter.value = null
  draft.value = emptyDraft(today)
  open.value = true
}

function startEditing(work: RecurringWork) {
  reset()
  editing.value = work.id
  editedReporter.value = work.reporter
  draft.value = draftOf(work)
  open.value = true
}

function close() {
  open.value = false
  editing.value = null
}

function save() {
  reset()
  const body = bodyOf(draft.value)
  const done = {
    onSuccess: () => {
      notify(t('itServiceAdmin.recurringWork.saved', { name: body.summary }))
      close()
    },
  }
  if (editing.value === null) {
    add.mutate(body, done)
  } else {
    change.mutate({ id: editing.value, ...body }, done)
  }
}

async function removeWork(work: RecurringWork) {
  const confirmed = await confirmAction({
    message: t('itServiceAdmin.recurringWork.removeConfirm', { name: work.summary }),
    action: t('common.delete'),
    destructive: true,
  })
  if (!confirmed) return
  reset()
  removal.mutate(work.id, {
    onSuccess: () => {
      notify(t('common.deleted', { name: work.summary }))
    },
  })
}
</script>

<template>
  <QueryState :queries="[works, requestTypes]">
    <div class="max-w-3xl space-y-6">
      <div :class="[cardClass, 'space-y-3 p-5']">
        <p class="text-sm text-muted">{{ t('itServiceAdmin.recurringWork.lead') }}</p>
        <button
          v-if="!open"
          type="button"
          :class="primaryButtonClass"
          :disabled="full"
          @click="startAdding"
        >
          {{ t('itServiceAdmin.recurringWork.add') }}
        </button>
        <p v-if="full" class="text-sm text-secondary">
          {{ t('itServiceAdmin.recurringWork.limit', { count: MAX_RECURRING_WORKS }) }}
        </p>
      </div>

      <form
        v-if="open"
        :class="[cardClass, 'space-y-4 p-5']"
        :aria-label="t('itServiceAdmin.recurringWork.formTitle')"
        @submit.prevent="save"
      >
        <h2 class="text-base font-semibold">
          {{
            editing === null
              ? t('itServiceAdmin.recurringWork.add')
              : t('itServiceAdmin.recurringWork.edit')
          }}
        </h2>
        <div class="space-y-1.5">
          <label for="recurring-summary" class="block text-sm font-medium">
            {{ t('itServiceAdmin.recurringWork.summary') }}
          </label>
          <input
            id="recurring-summary"
            v-model="draft.summary"
            required
            :maxlength="SUMMARY_LIMIT"
            :class="inputClass"
          />
          <p class="text-xs text-muted">{{ t('itServiceAdmin.recurringWork.summaryHint') }}</p>
        </div>
        <div class="space-y-1.5">
          <label for="recurring-details" class="block text-sm font-medium">
            {{ t('itServiceAdmin.recurringWork.details') }}
          </label>
          <textarea
            id="recurring-details"
            v-model="draft.details"
            rows="3"
            :maxlength="DETAILS_LIMIT"
            :class="inputClass"
          />
        </div>
        <div class="grid gap-4 sm:grid-cols-2">
          <div class="space-y-1.5">
            <label for="recurring-type" class="block text-sm font-medium">
              {{ t('itServiceAdmin.recurringWork.requestType') }}
            </label>
            <select id="recurring-type" v-model="draft.requestTypeId" required :class="inputClass">
              <option value="" disabled>{{ t('itServiceAdmin.email.pickRequestType') }}</option>
              <option v-for="type in requestTypes.data.value" :key="type.id" :value="type.id">
                {{ type.name }}
              </option>
            </select>
          </div>
          <div class="space-y-1.5">
            <label for="recurring-priority" class="block text-sm font-medium">
              {{ t('itServiceAdmin.recurringWork.priority') }}
            </label>
            <select id="recurring-priority" v-model="draft.priority" :class="inputClass">
              <option v-for="priority in priorities" :key="priority" :value="priority">
                {{ t(`request.priority.${priority}`) }}
              </option>
            </select>
          </div>
        </div>
        <div class="grid gap-4 sm:grid-cols-2">
          <div class="space-y-1.5">
            <label for="recurring-customer-search" class="block text-sm font-medium">
              {{ t('itServiceAdmin.recurringWork.findCustomer') }}
            </label>
            <input
              id="recurring-customer-search"
              v-model="customerText"
              type="search"
              :class="inputClass"
            />
          </div>
          <div class="space-y-1.5">
            <label for="recurring-reporter" class="block text-sm font-medium">
              {{ t('itServiceAdmin.recurringWork.reporter') }}
            </label>
            <select id="recurring-reporter" v-model="draft.reporterId" required :class="inputClass">
              <option value="" disabled>
                {{ t('itServiceAdmin.recurringWork.pickReporter') }}
              </option>
              <option v-for="person in reporters" :key="person.id" :value="person.id">
                {{ person.label }}
              </option>
            </select>
          </div>
        </div>
        <p class="text-xs text-muted">{{ t('itServiceAdmin.recurringWork.reporterHint') }}</p>
        <div class="grid gap-4 sm:grid-cols-3">
          <div class="space-y-1.5">
            <label for="recurring-frequency" class="block text-sm font-medium">
              {{ t('itServiceAdmin.recurringWork.frequency') }}
            </label>
            <select id="recurring-frequency" v-model="draft.frequency" :class="inputClass">
              <option v-for="frequency in frequencies" :key="frequency" :value="frequency">
                {{ t(`itServiceAdmin.recurringWork.frequencies.${frequency}`) }}
              </option>
            </select>
          </div>
          <div v-if="draft.frequency === 'WEEKLY'" class="space-y-1.5">
            <label for="recurring-weekday" class="block text-sm font-medium">
              {{ t('itServiceAdmin.recurringWork.weekday') }}
            </label>
            <select id="recurring-weekday" v-model="draft.weekday" :class="inputClass">
              <option v-for="weekday in weekdays" :key="weekday" :value="weekday">
                {{ t(`itServiceAdmin.recurringWork.weekdays.${weekday}`) }}
              </option>
            </select>
          </div>
          <template v-if="draft.frequency === 'MONTHLY'">
            <div class="space-y-1.5">
              <label for="recurring-month-day" class="block text-sm font-medium">
                {{ t('itServiceAdmin.recurringWork.monthDay') }}
              </label>
              <select id="recurring-month-day" v-model.number="draft.monthDay" :class="inputClass">
                <option v-for="day in monthDays" :key="day" :value="day">
                  {{
                    day === 31
                      ? t('itServiceAdmin.recurringWork.lastDay')
                      : t('itServiceAdmin.recurringWork.day', { day })
                  }}
                </option>
              </select>
            </div>
            <div class="space-y-1.5">
              <label for="recurring-interval" class="block text-sm font-medium">
                {{ t('itServiceAdmin.recurringWork.interval') }}
              </label>
              <select
                id="recurring-interval"
                v-model.number="draft.intervalMonths"
                :class="inputClass"
              >
                <option v-for="count in intervals" :key="count" :value="count">
                  {{
                    count === 1
                      ? t('itServiceAdmin.recurringWork.everyMonth')
                      : t('itServiceAdmin.recurringWork.everyMonths', { count })
                  }}
                </option>
              </select>
            </div>
          </template>
        </div>
        <div class="grid gap-4 sm:grid-cols-3">
          <div class="space-y-1.5">
            <label for="recurring-time" class="block text-sm font-medium">
              {{ t('itServiceAdmin.recurringWork.time') }}
            </label>
            <input
              id="recurring-time"
              v-model="draft.time"
              type="time"
              required
              :class="inputClass"
            />
          </div>
          <div class="space-y-1.5">
            <label for="recurring-starts" class="block text-sm font-medium">
              {{ t('itServiceAdmin.recurringWork.startsOn') }}
            </label>
            <input
              id="recurring-starts"
              v-model="draft.startsOn"
              type="date"
              required
              :class="inputClass"
            />
          </div>
          <div class="space-y-1.5">
            <label for="recurring-ends" class="block text-sm font-medium">
              {{ t('itServiceAdmin.recurringWork.endsOn') }}
            </label>
            <input id="recurring-ends" v-model="draft.endsOn" type="date" :class="inputClass" />
          </div>
        </div>
        <div class="space-y-1.5">
          <label for="recurring-holidays" class="block text-sm font-medium">
            {{ t('itServiceAdmin.recurringWork.holidays') }}
          </label>
          <select id="recurring-holidays" v-model="draft.holidayPolicy" :class="inputClass">
            <option v-for="policy in holidayPolicies" :key="policy" :value="policy">
              {{ t(`itServiceAdmin.recurringWork.holidayPolicies.${policy}`) }}
            </option>
          </select>
          <p class="text-xs text-muted">{{ t('itServiceAdmin.recurringWork.holidaysHint') }}</p>
        </div>
        <label class="flex items-center gap-2 text-sm">
          <input v-model="draft.enabled" type="checkbox" />
          {{ t('itServiceAdmin.recurringWork.enabled') }}
        </label>
        <p v-if="failure" role="alert" class="text-sm text-danger">{{ failure }}</p>
        <div class="flex gap-2">
          <button type="submit" :class="primaryButtonClass" :disabled="!ready || pending">
            {{ t('itServiceAdmin.recurringWork.save') }}
          </button>
          <button type="button" :class="quietButtonClass" @click="close">
            {{ t('common.cancel') }}
          </button>
        </div>
      </form>

      <div :class="[cardClass, 'p-5']">
        <p v-if="works.data.value?.length === 0" class="text-sm text-muted">
          {{ t('itServiceAdmin.recurringWork.none') }}
        </p>
        <ul v-else class="divide-y divide-line">
          <li
            v-for="work in works.data.value"
            :key="work.id"
            class="flex flex-wrap items-center justify-between gap-2 py-3"
          >
            <div class="min-w-0 space-y-0.5">
              <p class="text-sm font-medium wrap-anywhere">{{ work.summary }}</p>
              <p class="text-xs text-muted">
                {{ typeName(work) }} · {{ when(work) }} · {{ work.reporter.displayName }}
              </p>
              <p class="text-xs text-muted">
                {{
                  !work.enabled
                    ? t('itServiceAdmin.recurringWork.stopped')
                    : work.nextRunAt === null
                      ? t('itServiceAdmin.recurringWork.finished')
                      : t('itServiceAdmin.recurringWork.nextRunAt', {
                          date: formatDateTime(work.nextRunAt),
                        })
                }}
              </p>
            </div>
            <div class="flex gap-2">
              <button
                type="button"
                :class="secondaryButtonClass"
                :aria-label="`${t('itServiceAdmin.recurringWork.edit')}: ${work.summary}`"
                @click="startEditing(work)"
              >
                {{ t('itServiceAdmin.recurringWork.edit') }}
              </button>
              <button
                type="button"
                :class="quietButtonClass"
                :aria-label="`${t('common.delete')}: ${work.summary}`"
                :disabled="removal.isPending.value"
                @click="removeWork(work)"
              >
                {{ t('common.delete') }}
              </button>
            </div>
          </li>
        </ul>
        <p v-if="!open && failure" role="alert" class="text-sm text-danger">{{ failure }}</p>
      </div>
    </div>
  </QueryState>
</template>
