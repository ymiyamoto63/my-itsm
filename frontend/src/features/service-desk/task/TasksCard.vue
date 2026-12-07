<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { useStaff } from '@/features/service-desk/request'
import { useTeams } from '@/features/platform/team'
import { cardClass, inputClass, quietButtonClass, secondaryButtonClass } from '@/shared/ui/classes'
import ChoiceField, { type Choice } from '@/shared/ui/ChoiceField.vue'
import QueryState from '@/shared/ui/QueryState.vue'
import {
  changeOf,
  taskStatuses,
  TITLE_LIMIT,
  useAddTask,
  useChangeTask,
  useRemoveTask,
  useRequestTasks,
  type RequestTask,
  type TaskChange,
} from './api'

const props = defineProps<{ requestKey: string; itServiceKey: string }>()

const { t } = useI18n()
const tasks = useRequestTasks(() => props.requestKey)
const teams = useTeams(() => props.itServiceKey)
const staff = useStaff()
const adding = useAddTask(() => props.requestKey)
const changing = useChangeTask(() => props.requestKey)
const removing = useRemoveTask(() => props.requestKey)
const title = ref('')
const teamId = ref<string | null>(null)
const assigneeId = ref<string | null>(null)

const done = computed(() => (tasks.data.value ?? []).filter((task) => task.status === 'DONE'))
const failed = computed(
  () => adding.isError.value || changing.isError.value || removing.isError.value,
)

const statusChoices = computed<Choice<RequestTask['status']>[]>(() =>
  taskStatuses.map((status) => ({ value: status, label: t(`task.statuses.${status}`) })),
)

const teamChoices = computed<Choice<string>[]>(() => [
  { value: null, label: t('task.card.noTeam') },
  ...(teams.data.value ?? []).map((team) => ({ value: team.id, label: team.name })),
])

function peopleChoices(people: readonly { id: string; displayName: string }[]): Choice<string>[] {
  return [
    { value: null, label: t('task.card.noAssignee') },
    ...people.map((person) => ({ value: person.id, label: person.displayName })),
  ]
}

const staffChoices = computed(() => peopleChoices(staff.data.value ?? []))

function assigneeChoices(task: RequestTask): Choice<string>[] {
  const people = staff.data.value ?? []
  const current = task.assignee
  return current === null || people.some((person) => person.id === current.id)
    ? staffChoices.value
    : peopleChoices([current, ...people])
}

function changeStatus(task: RequestTask, status: RequestTask['status'] | null) {
  if (status !== null) change(task, { status })
}

function change(task: RequestTask, patch: Partial<TaskChange>) {
  changing.mutate({ ...changeOf(task), ...patch })
}

function add() {
  if (title.value.trim() === '' || adding.isPending.value) return
  adding.mutate(
    {
      title: title.value.trim(),
      teamId: teamId.value,
      assigneeId: assigneeId.value,
    },
    {
      onSuccess: () => {
        title.value = ''
        teamId.value = null
        assigneeId.value = null
      },
    },
  )
}
</script>

<template>
  <section :class="[cardClass, 'space-y-3 p-5']" :aria-labelledby="`tasks-${requestKey}`">
    <div class="flex items-baseline justify-between gap-2">
      <h2 :id="`tasks-${requestKey}`" class="text-sm font-semibold">{{ t('task.card.title') }}</h2>
      <p v-if="tasks.data.value && tasks.data.value.length > 0" class="text-xs text-muted">
        {{ t('task.card.progress', { done: done.length, total: tasks.data.value.length }) }}
      </p>
    </div>
    <p class="text-xs text-muted">{{ t('task.card.lead') }}</p>
    <p v-if="failed" role="alert" class="text-sm text-danger">{{ t('task.card.failed') }}</p>
    <QueryState :queries="[tasks]">
      <ul
        v-if="tasks.data.value && tasks.data.value.length > 0"
        class="divide-y divide-line text-sm"
      >
        <li v-for="task in tasks.data.value" :key="task.id" class="space-y-2 py-2">
          <div class="flex items-start gap-2">
            <p
              class="min-w-0 flex-1 break-words"
              :class="{ 'text-faint line-through ': task.status === 'DONE' }"
            >
              {{ task.title }}
            </p>
            <button
              type="button"
              :class="quietButtonClass"
              :disabled="removing.isPending.value"
              :aria-label="t('task.card.removeLabel', { title: task.title })"
              @click="removing.mutate(task.id)"
            >
              {{ t('task.card.remove') }}
            </button>
          </div>
          <div class="flex flex-wrap gap-2">
            <ChoiceField
              compact
              :model-value="task.status"
              :choices="statusChoices"
              :label="t('task.card.statusLabel', { title: task.title })"
              :disabled="changing.isPending.value"
              @update:model-value="(status) => changeStatus(task, status)"
            />
            <ChoiceField
              compact
              :model-value="task.team?.id ?? null"
              :choices="teamChoices"
              :label="t('task.card.teamLabel', { title: task.title })"
              :disabled="changing.isPending.value"
              @update:model-value="(teamId) => change(task, { teamId })"
            />
            <ChoiceField
              compact
              :model-value="task.assignee?.id ?? null"
              :choices="assigneeChoices(task)"
              :label="t('task.card.assigneeLabel', { title: task.title })"
              :disabled="changing.isPending.value"
              @update:model-value="(assigneeId) => change(task, { assigneeId })"
            />
          </div>
        </li>
      </ul>
      <p v-else class="text-sm text-muted">{{ t('task.card.empty') }}</p>
    </QueryState>
    <form class="space-y-2 border-t border-line pt-3" @submit.prevent="add">
      <label class="block text-xs font-medium text-secondary">
        {{ t('task.card.newTitle') }}
        <input v-model="title" :class="[inputClass, 'mt-1']" :maxlength="TITLE_LIMIT" />
      </label>
      <div class="flex flex-wrap gap-2">
        <ChoiceField
          v-model="teamId"
          compact
          :choices="teamChoices"
          :label="t('task.card.newTeam')"
        />
        <ChoiceField
          v-model="assigneeId"
          compact
          :choices="staffChoices"
          :label="t('task.card.newAssignee')"
        />
        <button
          type="submit"
          :class="secondaryButtonClass"
          :disabled="title.trim() === '' || adding.isPending.value"
        >
          {{ t('task.card.add') }}
        </button>
      </div>
    </form>
  </section>
</template>
