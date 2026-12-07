<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import EmptyState from '@/shared/ui/EmptyState.vue'
import QueryState from '@/shared/ui/QueryState.vue'
import { cardClass, primaryButtonClass, quietButtonClass } from '@/shared/ui/classes'
import {
  MAX_TEAMS,
  useChangeTeam,
  useCreateTeam,
  useDeleteTeam,
  useDepartmentTeams,
  type Team,
  type TeamBody,
} from './api'
import TeamForm from './TeamForm.vue'
import { confirmAction } from '@/shared/ui/confirm'
import { notify } from '@/shared/ui/toast'

const props = defineProps<{
  departmentId: string
  members: readonly { id: string; displayName: string }[]
}>()

const { t } = useI18n()
const teams = useDepartmentTeams(() => props.departmentId)
const create = useCreateTeam(() => props.departmentId)
const change = useChangeTeam()
const deletion = useDeleteTeam()
const adding = ref(false)
const editing = ref<string | null>(null)
const full = computed(() => (teams.data.value?.length ?? 0) >= MAX_TEAMS)

function startAdding() {
  create.reset()
  editing.value = null
  adding.value = true
}

function startEditing(team: Team) {
  change.reset()
  adding.value = false
  editing.value = team.id
}

function add(body: TeamBody) {
  create.mutate(body, {
    onSuccess: () => {
      adding.value = false
    },
  })
}

function save(id: string, body: TeamBody) {
  change.mutate(
    { id, ...body },
    {
      onSuccess: () => {
        editing.value = null
      },
    },
  )
}

async function removeTeam(team: Team) {
  const confirmed = await confirmAction({
    message: t('team.deleteConfirm', { name: team.name }),
    action: t('common.delete'),
    destructive: true,
  })
  if (!confirmed) return
  deletion.mutate(team.id, {
    onSuccess: () => {
      notify(t('common.deleted', { name: team.name }))
    },
  })
}
</script>

<template>
  <section class="space-y-4">
    <p class="text-sm text-slate-500 dark:text-slate-400">{{ t('team.lead') }}</p>
    <QueryState :queries="[teams]">
      <template v-if="teams.data.value">
        <div v-if="adding" :class="[cardClass, 'p-5']">
          <TeamForm
            :department-id="departmentId"
            :members="members"
            :initial="{ name: '', memberIds: [], assignment: 'MANUAL', requestTypeIds: [] }"
            :saving="create.isPending.value"
            :error="create.error.value"
            @save="add"
            @cancel="adding = false"
          />
        </div>
        <template v-else>
          <button type="button" :class="primaryButtonClass" :disabled="full" @click="startAdding">
            {{ t('team.add') }}
          </button>
          <p v-if="full" class="text-sm text-slate-500">
            {{ t('team.full', { count: MAX_TEAMS }) }}
          </p>
        </template>
        <EmptyState
          v-if="teams.data.value.length === 0 && !adding"
          class="mt-6"
          :message="t('team.empty')"
        />
        <ul class="space-y-3">
          <li v-for="team in teams.data.value" :key="team.id" :class="[cardClass, 'p-5']">
            <TeamForm
              v-if="editing === team.id"
              :initial="{
                name: team.name,
                memberIds: team.members.map((member) => member.id),
                assignment: team.assignment,
                requestTypeIds: team.requestTypes.map((type) => type.id),
              }"
              :department-id="departmentId"
              :members="members"
              :saving="change.isPending.value"
              :error="change.error.value"
              @save="(body) => save(team.id, body)"
              @cancel="editing = null"
            />
            <div v-else class="flex items-start gap-3">
              <div class="min-w-0 flex-1">
                <h3 class="font-semibold">{{ team.name }}</h3>
                <p class="mt-1 text-sm text-slate-600 dark:text-slate-300">
                  {{
                    team.members.length === 0
                      ? t('team.noMembers')
                      : team.members.map((member) => member.displayName).join('、')
                  }}
                </p>
                <p class="mt-1 text-xs text-slate-500 dark:text-slate-400">
                  {{ t(`team.assignments.${team.assignment}`) }}
                </p>
                <p
                  v-if="team.requestTypes.length > 0"
                  class="mt-1 text-xs text-slate-500 dark:text-slate-400"
                >
                  {{
                    t('team.handles', {
                      types: team.requestTypes
                        .map((type) =>
                          t('team.requestTypeOf', { service: type.itServiceName, type: type.name }),
                        )
                        .join('、'),
                    })
                  }}
                </p>
              </div>
              <button
                type="button"
                :class="quietButtonClass"
                :aria-label="t('team.editLabel', { name: team.name })"
                @click="startEditing(team)"
              >
                {{ t('team.edit') }}
              </button>
              <button
                type="button"
                :class="quietButtonClass"
                :aria-label="t('team.deleteLabel', { name: team.name })"
                :disabled="deletion.isPending.value"
                @click="removeTeam(team)"
              >
                {{ t('team.delete') }}
              </button>
            </div>
          </li>
        </ul>
        <p
          v-if="deletion.isError.value"
          role="alert"
          class="text-sm text-red-600 dark:text-red-400"
        >
          {{ t('common.deleteFailed') }}
        </p>
      </template>
    </QueryState>
  </section>
</template>
