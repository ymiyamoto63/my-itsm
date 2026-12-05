<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useTeams } from '@/features/platform/team'
import {
  cardClass,
  inlineInputClass,
  primaryButtonClass,
  quietButtonClass,
  secondaryButtonClass,
} from '@/shared/ui/classes'
import QueryState from '@/shared/ui/QueryState.vue'
import {
  TEMPLATE_LIMIT,
  TITLE_LIMIT,
  useSaveTaskTemplates,
  useTaskTemplates,
  type TaskTemplate,
} from './api'

const props = defineProps<{ supportDeskKey: string; requestTypeId: string }>()

const { t } = useI18n()
const templates = useTaskTemplates(
  () => props.supportDeskKey,
  () => props.requestTypeId,
)
const teams = useTeams(() => props.supportDeskKey)
const save = useSaveTaskTemplates(
  () => props.supportDeskKey,
  () => props.requestTypeId,
)
const rows = ref<{ title: string; teamId: string }[]>([])

watch(
  () => templates.data.value,
  (saved) => {
    rows.value = (saved ?? []).map((template) => ({
      title: template.title,
      teamId: template.teamId ?? '',
    }))
  },
  { immediate: true },
)

const complete = computed(() => rows.value.every((row) => row.title.trim() !== ''))

function submit() {
  if (!complete.value || save.isPending.value) return
  const tasks: TaskTemplate[] = rows.value.map((row) => ({
    title: row.title.trim(),
    teamId: row.teamId === '' ? null : row.teamId,
  }))
  save.mutate(tasks)
}
</script>

<template>
  <section
    :class="[cardClass, 'space-y-3 p-5']"
    :aria-labelledby="`task-templates-${requestTypeId}`"
  >
    <div>
      <h2 :id="`task-templates-${requestTypeId}`" class="text-sm font-semibold">
        {{ t('task.templates.title') }}
      </h2>
      <p class="mt-1 text-xs text-slate-500 dark:text-slate-400">{{ t('task.templates.lead') }}</p>
    </div>
    <QueryState :queries="[templates]">
      <form class="space-y-2" @submit.prevent="submit">
        <p v-if="rows.length === 0" class="text-sm text-slate-500 dark:text-slate-400">
          {{ t('task.templates.empty') }}
        </p>
        <div v-for="(row, index) in rows" :key="index" class="flex flex-wrap items-center gap-2">
          <input
            v-model="row.title"
            :class="[inlineInputClass, 'min-w-0 flex-1']"
            :maxlength="TITLE_LIMIT"
            :aria-label="t('task.templates.titleLabel', { number: index + 1 })"
          />
          <select
            v-model="row.teamId"
            :class="inlineInputClass"
            :aria-label="t('task.templates.teamLabel', { number: index + 1 })"
          >
            <option value="">{{ t('task.card.noTeam') }}</option>
            <option v-for="team in teams.data.value ?? []" :key="team.id" :value="team.id">
              {{ team.name }}
            </option>
          </select>
          <button
            type="button"
            :class="quietButtonClass"
            :aria-label="t('task.templates.removeLabel', { number: index + 1 })"
            @click="rows.splice(index, 1)"
          >
            {{ t('task.card.remove') }}
          </button>
        </div>
        <div class="flex flex-wrap items-center gap-2">
          <button
            type="button"
            :class="secondaryButtonClass"
            :disabled="rows.length >= TEMPLATE_LIMIT"
            @click="rows.push({ title: '', teamId: '' })"
          >
            {{ t('task.templates.add') }}
          </button>
          <button
            type="submit"
            :class="primaryButtonClass"
            :disabled="!complete || save.isPending.value"
          >
            {{ t('task.templates.save') }}
          </button>
          <p v-if="save.isSuccess.value" role="status" class="text-sm text-slate-500">
            {{ t('task.templates.saved') }}
          </p>
          <p v-if="save.isError.value" role="alert" class="text-sm text-red-600">
            {{ t('task.templates.failed') }}
          </p>
        </div>
      </form>
    </QueryState>
  </section>
</template>
