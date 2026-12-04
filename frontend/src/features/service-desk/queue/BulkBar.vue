<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import {
  priorities,
  useStaff,
  type Priority,
  type ServiceRequest,
} from '@/features/service-desk/request'
import { inlineInputClass, primaryButtonClass, quietButtonClass } from '@/shared/ui/classes'
import { useBulkChange, type BulkChange } from './api'
import { BULK_LIMIT, statusChoices } from './bulk-change'
import { typedLabels } from './labels'

const props = defineProps<{ selected: ServiceRequest[] }>()
const emit = defineEmits<{ clear: [] }>()

const UNASSIGNED = 'UNASSIGNED'

const { t } = useI18n()
const staff = useStaff()
const bulk = useBulkChange()
const assignee = ref('')
const priority = ref('')
const status = ref('')
const label = ref('')
const result = ref<{ updated: number; skipped: string[]; type: BulkChange['type'] } | null>(null)

const statuses = computed(() => statusChoices(props.selected))
const tooMany = computed(() => props.selected.length > BULK_LIMIT)

const change = computed<BulkChange | null>(() => {
  if (assignee.value !== '') {
    return { type: 'ASSIGN', assigneeId: assignee.value === UNASSIGNED ? null : assignee.value }
  }
  if (priority.value !== '') return { type: 'PRIORITY', priority: priority.value as Priority }
  if (status.value !== '') return { type: 'STATUS', status: status.value }
  const [typed] = typedLabels(label.value)
  if (typed !== undefined) return { type: 'LABEL', label: typed }
  return null
})

function choose(which: 'assignee' | 'priority' | 'status' | 'label', value: string) {
  assignee.value = which === 'assignee' ? value : ''
  priority.value = which === 'priority' ? value : ''
  status.value = which === 'status' ? value : ''
  label.value = which === 'label' ? value : ''
}

function apply() {
  const current = change.value
  if (current === null) return
  bulk.mutate(
    { keys: props.selected.map((request) => request.key), change: current },
    {
      onSuccess: (outcome) => {
        result.value = {
          updated: outcome.updated.length,
          skipped: outcome.skipped,
          type: current.type,
        }
        choose('assignee', '')
        emit('clear')
      },
    },
  )
}
</script>

<template>
  <div>
    <div
      v-if="selected.length > 0"
      role="region"
      :aria-label="t('queue.bulk.title')"
      class="mt-4 flex flex-wrap items-center gap-2 rounded-xl bg-brand-50 p-3 ring-1 ring-brand-200 dark:bg-brand-500/10 dark:ring-brand-500/30"
    >
      <span class="text-sm font-semibold">
        {{ t('queue.bulk.selected', { count: selected.length }) }}
      </span>
      <select
        :value="assignee"
        :aria-label="t('queue.bulk.assignee')"
        :class="inlineInputClass"
        @change="choose('assignee', ($event.target as HTMLSelectElement).value)"
      >
        <option value="">{{ t('queue.bulk.assignee') }}</option>
        <option :value="UNASSIGNED">{{ t('queue.unassigned') }}</option>
        <option v-for="member in staff.data.value" :key="member.id" :value="member.id">
          {{ member.displayName }}
        </option>
      </select>
      <select
        :value="priority"
        :aria-label="t('queue.bulk.priority')"
        :class="inlineInputClass"
        @change="choose('priority', ($event.target as HTMLSelectElement).value)"
      >
        <option value="">{{ t('queue.bulk.priority') }}</option>
        <option v-for="option in priorities" :key="option" :value="option">
          {{ t(`request.priority.${option}`) }}
        </option>
      </select>
      <select
        :value="status"
        :aria-label="t('queue.bulk.status')"
        :class="inlineInputClass"
        @change="choose('status', ($event.target as HTMLSelectElement).value)"
      >
        <option value="">{{ t('queue.bulk.status') }}</option>
        <option v-for="choice in statuses" :key="choice.name" :value="choice.name">
          {{ t('queue.bulk.statusChoice', { name: choice.name, count: choice.applicable }) }}
        </option>
      </select>
      <input
        :value="label"
        :aria-label="t('queue.bulk.label')"
        :placeholder="t('queue.bulk.label')"
        :class="[inlineInputClass, 'w-40']"
        @input="choose('label', ($event.target as HTMLInputElement).value)"
      />
      <button
        type="button"
        :class="primaryButtonClass"
        :disabled="change === null || tooMany || bulk.isPending.value"
        @click="apply"
      >
        {{ t('queue.bulk.apply', { count: selected.length }) }}
      </button>
      <button type="button" :class="quietButtonClass" @click="emit('clear')">
        {{ t('queue.bulk.clear') }}
      </button>
      <p v-if="tooMany" class="w-full text-sm text-red-600">
        {{ t('queue.bulk.tooMany', { count: BULK_LIMIT }) }}
      </p>
      <p v-if="bulk.isError.value" role="alert" class="w-full text-sm text-red-600">
        {{ t('queue.bulk.failed') }}
      </p>
    </div>
    <p v-if="result" role="status" class="mt-3 text-sm text-slate-600 dark:text-slate-300">
      {{ t('queue.bulk.done', { count: result.updated }) }}
      <template v-if="result.skipped.length > 0 && result.type === 'LABEL'">
        {{ t('queue.bulk.skippedLabel', { keys: result.skipped.join('、') }) }}
      </template>
      <template v-else-if="result.skipped.length > 0">
        {{ t('queue.bulk.skipped', { keys: result.skipped.join('、') }) }}
      </template>
    </p>
  </div>
</template>
