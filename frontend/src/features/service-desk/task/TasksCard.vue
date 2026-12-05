<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { useStaff } from '@/features/service-desk/request'
import { useTeams } from '@/features/platform/team'
import {
  cardClass,
  inlineInputClass,
  inputClass,
  quietButtonClass,
  secondaryButtonClass,
} from '@/shared/ui/classes'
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

const props = defineProps<{ requestKey: string; supportDeskKey: string }>()

const { t } = useI18n()
const tasks = useRequestTasks(() => props.requestKey)
const teams = useTeams(() => props.supportDeskKey)
const staff = useStaff()
const adding = useAddTask(() => props.requestKey)
const changing = useChangeTask(() => props.requestKey)
const removing = useRemoveTask(() => props.requestKey)
const title = ref('')
const teamId = ref('')
const assigneeId = ref('')

const done = computed(() => (tasks.data.value ?? []).filter((task) => task.status === 'DONE'))
const failed = computed(
  () => adding.isError.value || changing.isError.value || removing.isError.value,
)

function assigneeChoices(task: RequestTask): { id: string; displayName: string }[] {
  const people = staff.data.value ?? []
  const current = task.assignee
  return current === null || people.some((person) => person.id === current.id)
    ? people
    : [current, ...people]
}

function optional(value: string): string | null {
  return value === '' ? null : value
}

function selected(event: Event): string {
  return (event.target as HTMLSelectElement).value
}

function change(task: RequestTask, patch: Partial<TaskChange>) {
  changing.mutate({ ...changeOf(task), ...patch })
}

function add() {
  if (title.value.trim() === '' || adding.isPending.value) return
  adding.mutate(
    {
      title: title.value.trim(),
      teamId: optional(teamId.value),
      assigneeId: optional(assigneeId.value),
    },
    {
      onSuccess: () => {
        title.value = ''
        teamId.value = ''
        assigneeId.value = ''
      },
    },
  )
}
</script>

<template>
  <section :class="[cardClass, 'space-y-3 p-5']" :aria-labelledby="`tasks-${requestKey}`">
    <div class="flex items-baseline justify-between gap-2">
      <h2 :id="`tasks-${requestKey}`" class="text-sm font-semibold">{{ t('task.card.title') }}</h2>
      <p
        v-if="tasks.data.value && tasks.data.value.length > 0"
        class="text-xs text-slate-500 dark:text-slate-400"
      >
        {{ t('task.card.progress', { done: done.length, total: tasks.data.value.length }) }}
      </p>
    </div>
    <p class="text-xs text-slate-500 dark:text-slate-400">{{ t('task.card.lead') }}</p>
    <p v-if="failed" role="alert" class="text-sm text-red-600">{{ t('task.card.failed') }}</p>
    <QueryState :queries="[tasks]">
      <ul
        v-if="tasks.data.value && tasks.data.value.length > 0"
        class="divide-y divide-slate-200 text-sm dark:divide-slate-800"
      >
        <li v-for="task in tasks.data.value" :key="task.id" class="space-y-2 py-2">
          <div class="flex items-start gap-2">
            <p
              class="min-w-0 flex-1 break-words"
              :class="{ 'text-slate-400 line-through dark:text-slate-500': task.status === 'DONE' }"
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
            <select
              :class="[inlineInputClass, 'py-1']"
              :value="task.status"
              :aria-label="t('task.card.statusLabel', { title: task.title })"
              :disabled="changing.isPending.value"
              @change="change(task, { status: selected($event) as RequestTask['status'] })"
            >
              <option v-for="status in taskStatuses" :key="status" :value="status">
                {{ t(`task.statuses.${status}`) }}
              </option>
            </select>
            <select
              :class="[inlineInputClass, 'py-1']"
              :value="task.team?.id ?? ''"
              :aria-label="t('task.card.teamLabel', { title: task.title })"
              :disabled="changing.isPending.value"
              @change="change(task, { teamId: optional(selected($event)) })"
            >
              <option value="">{{ t('task.card.noTeam') }}</option>
              <option v-for="team in teams.data.value ?? []" :key="team.id" :value="team.id">
                {{ team.name }}
              </option>
            </select>
            <select
              :class="[inlineInputClass, 'py-1']"
              :value="task.assignee?.id ?? ''"
              :aria-label="t('task.card.assigneeLabel', { title: task.title })"
              :disabled="changing.isPending.value"
              @change="change(task, { assigneeId: optional(selected($event)) })"
            >
              <option value="">{{ t('task.card.noAssignee') }}</option>
              <option v-for="person in assigneeChoices(task)" :key="person.id" :value="person.id">
                {{ person.displayName }}
              </option>
            </select>
          </div>
        </li>
      </ul>
      <p v-else class="text-sm text-slate-500 dark:text-slate-400">{{ t('task.card.empty') }}</p>
    </QueryState>
    <form
      class="space-y-2 border-t border-slate-200 pt-3 dark:border-slate-800"
      @submit.prevent="add"
    >
      <label class="block text-xs font-medium text-slate-600 dark:text-slate-300">
        {{ t('task.card.newTitle') }}
        <input v-model="title" :class="[inputClass, 'mt-1']" :maxlength="TITLE_LIMIT" />
      </label>
      <div class="flex flex-wrap gap-2">
        <select v-model="teamId" :class="inlineInputClass" :aria-label="t('task.card.newTeam')">
          <option value="">{{ t('task.card.noTeam') }}</option>
          <option v-for="team in teams.data.value ?? []" :key="team.id" :value="team.id">
            {{ team.name }}
          </option>
        </select>
        <select
          v-model="assigneeId"
          :class="inlineInputClass"
          :aria-label="t('task.card.newAssignee')"
        >
          <option value="">{{ t('task.card.noAssignee') }}</option>
          <option v-for="person in staff.data.value ?? []" :key="person.id" :value="person.id">
            {{ person.displayName }}
          </option>
        </select>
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
