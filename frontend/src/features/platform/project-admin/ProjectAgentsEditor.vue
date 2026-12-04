<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useAccounts } from '@/features/platform/user-admin'
import { HttpError } from '@/shared/api/http'
import { cardClass, primaryButtonClass } from '@/shared/ui/classes'
import QueryState from '@/shared/ui/QueryState.vue'
import {
  agentAccesses,
  useProjectAgents,
  useSaveProjectAgents,
  type AgentAccess,
  type ProjectAgentsInput,
} from './project-agents-api'

const props = defineProps<{ projectKey: string }>()

const { t } = useI18n()
const current = useProjectAgents(() => props.projectKey)
const accounts = useAccounts({ text: '', role: 'AGENT' })
const save = useSaveProjectAgents(() => props.projectKey)

const access = ref<AgentAccess>('ALL_AGENTS')
const agentIds = ref<string[]>([])
const baseline = ref('')

function inputOf(): ProjectAgentsInput {
  return { access: access.value, agentIds: [...agentIds.value].sort() }
}

watch(
  () => current.data.value,
  (agents) => {
    if (agents === undefined) return
    access.value = agents.access
    agentIds.value = agents.agents.map((agent) => agent.id)
    baseline.value = JSON.stringify(inputOf())
  },
  { immediate: true },
)

const candidates = computed(() =>
  (accounts.data.value ?? []).filter(
    (account) => account.status === 'ACTIVE' || agentIds.value.includes(account.id),
  ),
)
const dirty = computed(() => JSON.stringify(inputOf()) !== baseline.value)
const saveError = computed(() => {
  const error = save.error.value
  if (error === null) return null
  return error instanceof HttpError && error.detail !== undefined
    ? error.detail
    : t('common.saveFailed')
})
</script>

<template>
  <QueryState :queries="[current, accounts]">
    <form
      :class="[cardClass, 'max-w-3xl space-y-5 p-5']"
      :aria-label="t('projectAdmin.projectAgents.title')"
      @submit.prevent="save.mutate(inputOf())"
    >
      <div>
        <h2 class="text-base font-semibold">{{ t('projectAdmin.projectAgents.title') }}</h2>
        <p class="mt-1 text-sm text-slate-500 dark:text-slate-400">
          {{ t('projectAdmin.projectAgents.lead') }}
        </p>
      </div>
      <fieldset class="space-y-2 text-sm">
        <legend class="sr-only">{{ t('projectAdmin.projectAgents.title') }}</legend>
        <label v-for="option in agentAccesses" :key="option" class="flex items-center gap-2">
          <input v-model="access" type="radio" name="agent-access" :value="option" />
          {{ t(`projectAdmin.projectAgents.accesses.${option}`) }}
        </label>
      </fieldset>

      <fieldset v-if="access === 'LISTED'" class="text-sm">
        <legend class="font-medium">{{ t('projectAdmin.projectAgents.agents') }}</legend>
        <p v-if="candidates.length === 0" class="mt-1 text-slate-500 dark:text-slate-400">
          {{ t('projectAdmin.projectAgents.noAgents') }}
        </p>
        <div class="mt-1 flex flex-wrap gap-x-4 gap-y-1">
          <label v-for="agent in candidates" :key="agent.id" class="flex items-center gap-2">
            <input
              v-model="agentIds"
              type="checkbox"
              :value="agent.id"
              class="size-4 rounded border-slate-300 dark:border-slate-600"
            />
            {{ agent.displayName }}
          </label>
        </div>
      </fieldset>

      <div class="flex flex-wrap items-center gap-3">
        <button
          type="submit"
          :class="primaryButtonClass"
          :disabled="!dirty || save.isPending.value"
        >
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
          {{ t('projectAdmin.projectAgents.saved') }}
        </span>
        <p v-if="saveError" role="alert" class="w-full text-sm text-red-600 dark:text-red-400">
          {{ saveError }}
        </p>
      </div>
    </form>
  </QueryState>
</template>
