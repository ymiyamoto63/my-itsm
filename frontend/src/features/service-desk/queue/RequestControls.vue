<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { useCurrentUser } from '@/features/platform/auth'
import {
  isOpen,
  priorities,
  StatusBadge,
  useChangeRequest,
  useStaff,
  type Priority,
  type ServiceRequest,
} from '@/features/service-desk/request'
import { useRequestTasks } from '@/features/service-desk/task'
import { useTeams } from '@/features/platform/team'
import { HttpError } from '@/shared/api/http'
import { cardClass, inputClass, secondaryButtonClass } from '@/shared/ui/classes'
import LabelEditor from './LabelEditor.vue'
import SlaPanel from './SlaPanel.vue'

const props = defineProps<{ request: ServiceRequest }>()

const { t } = useI18n()
const { data: me } = useCurrentUser()
const staff = useStaff()
const teams = useTeams(() => props.request.supportDeskKey)
const change = useChangeRequest(() => props.request.key)
const tasks = useRequestTasks(() => props.request.key)
const unfinished = computed(() => (tasks.data.value ?? []).some((task) => task.status !== 'DONE'))

const changeError = computed(() => {
  const error = change.error.value
  if (error === null) return null
  return error instanceof HttpError && error.status === 409
    ? t('queue.conflict')
    : t('queue.changeFailed')
})

function assign(assigneeId: string | null) {
  change.mutate({ kind: 'assignee', assigneeId })
}

function onAssigneeChange(event: Event) {
  const value = (event.target as HTMLSelectElement).value
  assign(value === '' ? null : value)
}

function onTeamChange(event: Event) {
  const value = (event.target as HTMLSelectElement).value
  change.mutate({ kind: 'team', teamId: value === '' ? null : value })
}

function onPriorityChange(event: Event) {
  change.mutate({
    kind: 'priority',
    priority: (event.target as HTMLSelectElement).value as Priority,
  })
}
</script>

<template>
  <aside :class="[cardClass, 'space-y-6 p-5']">
    <p v-if="changeError" role="alert" class="text-sm text-red-600">{{ changeError }}</p>

    <div>
      <h2 class="text-xs font-medium text-slate-500 dark:text-slate-400">
        {{ t('queue.status') }}
      </h2>
      <div class="mt-1.5"><StatusBadge :status="request.status" /></div>
      <p v-if="request.nextStatuses.length === 0" class="mt-3 text-xs text-slate-500">
        {{ t('queue.noNextStatus') }}
      </p>
      <div v-else class="mt-3">
        <p class="text-xs text-slate-500 dark:text-slate-400">{{ t('queue.moveTo') }}</p>
        <div class="mt-1.5 flex flex-wrap gap-2">
          <button
            v-for="next in request.nextStatuses"
            :key="next.id"
            type="button"
            :class="secondaryButtonClass"
            :disabled="change.isPending.value || (unfinished && !isOpen(next.category))"
            @click="change.mutate({ kind: 'status', statusId: next.id })"
          >
            {{ next.name }}
          </button>
        </div>
        <p
          v-if="unfinished && request.nextStatuses.some((next) => !isOpen(next.category))"
          class="mt-2 text-xs text-slate-500 dark:text-slate-400"
        >
          {{ t('task.unfinished') }}
        </p>
      </div>
    </div>

    <div>
      <label for="assignee" class="text-xs font-medium text-slate-500 dark:text-slate-400">
        {{ t('queue.assignee') }}
      </label>
      <select
        id="assignee"
        :class="[inputClass, 'mt-1.5']"
        :value="request.assignee?.id ?? ''"
        :disabled="change.isPending.value"
        @change="onAssigneeChange"
      >
        <option value="">{{ t('queue.unassigned') }}</option>
        <option v-for="member in staff.data.value" :key="member.id" :value="member.id">
          {{ member.displayName }}
        </option>
      </select>
      <button
        v-if="me && request.assignee?.id !== me.id"
        type="button"
        class="mt-1.5 text-xs text-brand-600 hover:underline disabled:opacity-50"
        :disabled="change.isPending.value"
        @click="assign(me.id)"
      >
        {{ t('queue.assignToMe') }}
      </button>
    </div>

    <div>
      <label for="team" class="text-xs font-medium text-slate-500 dark:text-slate-400">
        {{ t('queue.team') }}
      </label>
      <select
        id="team"
        :class="[inputClass, 'mt-1.5']"
        :value="request.team?.id ?? ''"
        :disabled="change.isPending.value"
        @change="onTeamChange"
      >
        <option value="">{{ t('queue.noTeam') }}</option>
        <option v-for="team in teams.data.value" :key="team.id" :value="team.id">
          {{ team.name }}
        </option>
      </select>
    </div>

    <div>
      <label for="priority" class="text-xs font-medium text-slate-500 dark:text-slate-400">
        {{ t('queue.priority') }}
      </label>
      <select
        id="priority"
        :class="[inputClass, 'mt-1.5']"
        :value="request.priority"
        :disabled="change.isPending.value"
        @change="onPriorityChange"
      >
        <option v-for="priority in priorities" :key="priority" :value="priority">
          {{ t(`request.priority.${priority}`) }}
        </option>
      </select>
    </div>

    <LabelEditor
      :labels="request.labels"
      :disabled="change.isPending.value"
      @change="(labels) => change.mutate({ kind: 'labels', labels })"
    />

    <SlaPanel :request-key="request.key" />
  </aside>
</template>
