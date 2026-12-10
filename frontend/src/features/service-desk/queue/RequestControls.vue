<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { useCurrentUser } from '@/features/platform/auth'
import {
  isOpen,
  priorities,
  PriorityLabel,
  StatusBadge,
  useChangeRequest,
  useStaff,
  type Priority,
  type ServiceRequest,
} from '@/features/service-desk/request'
import { useRequestTasks } from '@/features/service-desk/task'
import { useTeams } from '@/features/platform/team'
import { HttpError } from '@/shared/api/http'
import ChoiceField, { type Choice } from '@/shared/ui/ChoiceField.vue'
import PersonAvatar from '@/shared/ui/PersonAvatar.vue'
import { cardClass, secondaryButtonClass } from '@/shared/ui/classes'
import LabelEditor from './LabelEditor.vue'
import SlaPanel from './SlaPanel.vue'

const props = defineProps<{ request: ServiceRequest }>()

const { t } = useI18n()
const { data: me } = useCurrentUser()
const staff = useStaff()
const teams = useTeams(() => props.request.itServiceKey)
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

defineExpose({
  assignToMe: () => {
    if (me.value && props.request.assignee?.id !== me.value.id && !change.isPending.value)
      assign(me.value.id)
  },
})

const assignees = computed<Choice<string>[]>(() => [
  { value: null, label: t('queue.unassigned') },
  ...(staff.data.value ?? []).map((member) => ({ value: member.id, label: member.displayName })),
])

const teamChoices = computed<Choice<string>[]>(() => [
  { value: null, label: t('queue.noTeam') },
  ...(teams.data.value ?? []).map((team) => ({ value: team.id, label: team.name })),
])

const priorityChoices = computed<Choice<Priority>[]>(() =>
  priorities.map((priority) => ({ value: priority, label: t(`request.priority.${priority}`) })),
)

function changePriority(priority: Priority | null) {
  if (priority !== null) change.mutate({ kind: 'priority', priority })
}
</script>

<template>
  <aside :class="[cardClass, 'space-y-6 p-5']">
    <p v-if="changeError" role="alert" class="text-sm text-danger">{{ changeError }}</p>

    <div>
      <h2 class="text-xs font-medium text-muted">
        {{ t('queue.status') }}
      </h2>
      <div class="mt-1.5"><StatusBadge :status="request.status" /></div>
      <p v-if="request.nextStatuses.length === 0" class="mt-3 text-xs text-muted">
        {{ t('queue.noNextStatus') }}
      </p>
      <div v-else class="mt-3">
        <p class="text-xs text-muted">{{ t('queue.moveTo') }}</p>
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
          class="mt-2 text-xs text-muted"
        >
          {{ t('task.unfinished') }}
        </p>
      </div>
    </div>

    <div>
      <label for="assignee" class="text-xs font-medium text-muted">
        {{ t('queue.assignee') }}
      </label>
      <div class="mt-1">
        <ChoiceField
          id="assignee"
          :label="t('queue.assignee')"
          :model-value="request.assignee?.id ?? null"
          :choices="assignees"
          :disabled="change.isPending.value"
          @update:model-value="assign"
        >
          <template #choice="{ choice }">
            <PersonAvatar v-if="choice.value !== null" :name="choice.label" />
            <span :class="['truncate', choice.value === null && 'text-muted']">{{
              choice.label
            }}</span>
          </template>
        </ChoiceField>
      </div>
      <button
        v-if="me && request.assignee?.id !== me.id"
        type="button"
        class="mt-1.5 text-xs text-primary hover:underline disabled:opacity-50"
        :disabled="change.isPending.value"
        @click="assign(me.id)"
      >
        {{ t('queue.assignToMe') }}
      </button>
    </div>

    <div>
      <label for="team" class="text-xs font-medium text-muted">
        {{ t('queue.team') }}
      </label>
      <div class="mt-1">
        <ChoiceField
          id="team"
          :label="t('queue.team')"
          :model-value="request.team?.id ?? null"
          :choices="teamChoices"
          :disabled="change.isPending.value"
          @update:model-value="(teamId) => change.mutate({ kind: 'team', teamId })"
        >
          <template #choice="{ choice }">
            <span :class="['truncate', choice.value === null && 'text-muted']">{{
              choice.label
            }}</span>
          </template>
        </ChoiceField>
      </div>
    </div>

    <div>
      <label for="priority" class="text-xs font-medium text-muted">
        {{ t('queue.priority') }}
      </label>
      <div class="mt-1">
        <ChoiceField
          id="priority"
          :label="t('queue.priority')"
          :model-value="request.priority"
          :choices="priorityChoices"
          :disabled="change.isPending.value"
          @update:model-value="changePriority"
        >
          <template #choice="{ choice }">
            <PriorityLabel v-if="choice.value !== null" :priority="choice.value" />
          </template>
        </ChoiceField>
      </div>
    </div>

    <LabelEditor
      :labels="request.labels"
      :disabled="change.isPending.value"
      @change="(labels) => change.mutate({ kind: 'labels', labels })"
    />

    <SlaPanel :request-key="request.key" />
  </aside>
</template>
