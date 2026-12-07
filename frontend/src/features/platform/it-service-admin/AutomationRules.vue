<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { handlersOf, useDepartments } from '@/features/platform/department'
import { useRequestTypes, useItService } from '@/features/platform/it-service'
import { useStaff } from '@/features/service-desk/request'
import { useTeams } from '@/features/platform/team'
import { cardClass, primaryButtonClass, quietButtonClass } from '@/shared/ui/classes'
import EmptyState from '@/shared/ui/EmptyState.vue'
import QueryState from '@/shared/ui/QueryState.vue'
import AutomationRuleEditor from './AutomationRuleEditor.vue'
import {
  useAutomationRules,
  useDeleteAutomationRule,
  type AutomationRule,
  type RuleAction,
} from './automation-api'
import { hoursOf, isTimed, newRule } from './automation-draft'
import RuleRuns from './RuleRuns.vue'
import { useWorkflow } from './workflow-api'

const props = defineProps<{ itServiceKey: string }>()

const { t } = useI18n()
const rules = useAutomationRules(() => props.itServiceKey)
const requestTypes = useRequestTypes(() => props.itServiceKey)
const workflow = useWorkflow(() => props.itServiceKey)
const staff = useStaff()
const departments = useDepartments()
const itService = useItService(() => props.itServiceKey)
const handlers = computed(() =>
  handlersOf(departments.data.value ?? [], itService.data.value?.departmentId),
)
const teams = useTeams(() => props.itServiceKey)
const deleteRule = useDeleteAutomationRule(() => props.itServiceKey)

const statuses = computed(() =>
  (workflow.data.value?.statuses ?? []).flatMap((status) =>
    status.id === null ? [] : [{ id: status.id, name: status.name }],
  ),
)
const NEW = 'new'
const editing = ref<string | null>(null)
const confirming = ref<string | null>(null)
const showingRuns = ref<string | null>(null)

function nameIn<T extends { id: string }>(
  items: T[] | undefined,
  id: string,
  name: (item: T) => string,
) {
  const item = items?.find((candidate) => candidate.id === id)
  return item === undefined ? '?' : name(item)
}

function describe(action: RuleAction): string {
  switch (action.type) {
    case 'ASSIGN':
      return action.assignee === null
        ? t('itServiceAdmin.automation.summary.unassign')
        : t('itServiceAdmin.automation.summary.assign', {
            name: nameIn(staff.data.value, action.assignee, (member) => member.displayName),
          })
    case 'SET_PRIORITY':
      return t('itServiceAdmin.automation.summary.priority', {
        priority: t(`request.priority.${action.priority}`),
      })
    case 'MOVE_TO':
      return t('itServiceAdmin.automation.summary.moveTo', {
        status: nameIn(statuses.value, action.status, (status) => status.name),
      })
    case 'ADD_LABEL':
      return t('itServiceAdmin.automation.summary.addLabel', { label: action.label })
    case 'REMOVE_LABEL':
      return t('itServiceAdmin.automation.summary.removeLabel', { label: action.label })
    case 'HAND_OVER':
      return t('itServiceAdmin.automation.summary.handOver', {
        team: nameIn(teams.data.value, action.team, (team) => team.name),
      })
    case 'COMMENT':
      return t(
        `itServiceAdmin.automation.summary.${action.internal ? 'internalComment' : 'comment'}`,
        {
          body: action.body.length > 40 ? `${action.body.slice(0, 40)}…` : action.body,
        },
      )
    case 'NOTIFY':
      return t('itServiceAdmin.automation.summary.notify', {
        to: action.address ?? t(`itServiceAdmin.automation.recipients.${action.recipient}`),
        subject: action.subject,
      })
    case 'WEBHOOK':
      return t('itServiceAdmin.automation.summary.webhook', { url: action.url })
    case 'CHAT':
      return t('itServiceAdmin.automation.summary.chat', {
        service: t(`itServiceAdmin.automation.chatServices.${action.service}`),
        message: action.message.length > 40 ? `${action.message.slice(0, 40)}…` : action.message,
      })
  }
}

function whenOf(rule: AutomationRule): string {
  if (isTimed(rule.trigger)) {
    return t(`itServiceAdmin.automation.timedTriggers.${rule.trigger}`, {
      hours: hoursOf(rule.waitMinutes),
    })
  }
  return t(`itServiceAdmin.automation.triggers.${rule.trigger}`)
}

function conditionsOf(rule: AutomationRule): string[] {
  const { requestTypes: types, priorities, statuses: wanted } = rule.conditions
  const parts: string[] = []
  if (types.length > 0) {
    parts.push(
      types.map((id) => nameIn(requestTypes.data.value, id, (type) => type.name)).join('・'),
    )
  }
  if (priorities.length > 0) {
    parts.push(priorities.map((priority) => t(`request.priority.${priority}`)).join('・'))
  }
  if (wanted.length > 0) {
    parts.push(wanted.map((id) => nameIn(statuses.value, id, (status) => status.name)).join('・'))
  }
  const { workCategories, labels, assignee } = rule.conditions
  if (workCategories.length > 0) {
    parts.push(workCategories.map((category) => t(`request.workCategory.${category}`)).join('・'))
  }
  if (labels.length > 0) {
    parts.push(t('itServiceAdmin.automation.summary.labels', { labels: labels.join('・') }))
  }
  if (assignee !== 'ANY') {
    parts.push(t(`itServiceAdmin.automation.assigneePresences.${assignee}`))
  }
  return parts
}
</script>

<template>
  <QueryState :queries="[rules, requestTypes, workflow, staff, teams]">
    <div class="max-w-3xl space-y-4">
      <div class="flex flex-wrap items-start justify-between gap-3">
        <p class="max-w-xl text-sm text-slate-500 dark:text-slate-400">
          {{ t('itServiceAdmin.automation.lead') }}
        </p>
        <button
          v-if="editing === null"
          type="button"
          :class="primaryButtonClass"
          @click="editing = NEW"
        >
          {{ t('itServiceAdmin.automation.newRule') }}
        </button>
      </div>

      <AutomationRuleEditor
        v-if="editing === NEW"
        :it-service-key="itServiceKey"
        :rule-id="null"
        :initial="newRule()"
        :request-types="requestTypes.data.value ?? []"
        :statuses="statuses"
        :staff="handlers"
        :teams="teams.data.value ?? []"
        @done="editing = null"
      />

      <EmptyState
        v-if="rules.data.value?.length === 0 && editing !== NEW"
        class="mt-6"
        :message="t('itServiceAdmin.automation.noRules')"
      />

      <ul class="space-y-3">
        <li v-for="rule in rules.data.value" :key="rule.id">
          <AutomationRuleEditor
            v-if="editing === rule.id"
            :it-service-key="itServiceKey"
            :rule-id="rule.id"
            :initial="rule"
            :request-types="requestTypes.data.value ?? []"
            :statuses="statuses"
            :staff="handlers"
            :teams="teams.data.value ?? []"
            @done="editing = null"
          />
          <article v-else :class="[cardClass, 'space-y-3 p-4']" :aria-label="rule.name">
            <header class="flex flex-wrap items-center gap-2">
              <h3 class="font-semibold">{{ rule.name }}</h3>
              <span
                :class="[
                  'rounded-full px-2 py-0.5 text-xs font-medium',
                  rule.enabled
                    ? 'bg-emerald-100 text-emerald-800 dark:bg-emerald-500/20 dark:text-emerald-200'
                    : 'bg-slate-100 text-slate-600 dark:bg-slate-800 dark:text-slate-300',
                ]"
              >
                {{ t(`itServiceAdmin.automation.${rule.enabled ? 'enabled' : 'disabled'}`) }}
              </span>
              <div class="ml-auto flex gap-1">
                <button
                  type="button"
                  :class="quietButtonClass"
                  @click="showingRuns = showingRuns === rule.id ? null : rule.id"
                >
                  {{ t('itServiceAdmin.automation.runs') }}
                </button>
                <button
                  type="button"
                  :class="quietButtonClass"
                  :disabled="editing !== null"
                  @click="editing = rule.id"
                >
                  {{ t('itServiceAdmin.automation.edit') }}
                </button>
                <button type="button" :class="quietButtonClass" @click="confirming = rule.id">
                  {{ t('itServiceAdmin.automation.delete') }}
                </button>
              </div>
            </header>
            <dl class="grid gap-x-4 gap-y-1 text-sm sm:grid-cols-[6rem_minmax(0,1fr)]">
              <dt class="text-slate-500">{{ t('itServiceAdmin.automation.when') }}</dt>
              <dd>{{ whenOf(rule) }}</dd>
              <dt class="text-slate-500">{{ t('itServiceAdmin.automation.conditions') }}</dt>
              <dd>
                {{
                  conditionsOf(rule).length === 0
                    ? t('itServiceAdmin.automation.any')
                    : conditionsOf(rule).join(' / ')
                }}
              </dd>
              <dt class="text-slate-500">{{ t('itServiceAdmin.automation.then') }}</dt>
              <dd>
                <ol class="list-inside list-decimal">
                  <li v-for="(action, position) in rule.actions" :key="position">
                    {{ describe(action) }}
                  </li>
                </ol>
              </dd>
            </dl>
            <div
              v-if="confirming === rule.id"
              role="alertdialog"
              class="flex flex-wrap items-center gap-3 rounded-lg bg-red-50 px-3 py-2 text-sm dark:bg-red-500/10"
            >
              <span>{{ t('itServiceAdmin.automation.confirmDelete', { name: rule.name }) }}</span>
              <button
                type="button"
                class="font-semibold text-red-700 hover:underline dark:text-red-300"
                :disabled="deleteRule.isPending.value"
                @click="deleteRule.mutate(rule.id)"
              >
                {{ t('itServiceAdmin.automation.delete') }}
              </button>
              <button type="button" :class="quietButtonClass" @click="confirming = null">
                {{ t('itServiceAdmin.automation.cancel') }}
              </button>
            </div>
            <div
              v-if="showingRuns === rule.id"
              class="border-t border-slate-100 pt-3 dark:border-slate-800"
            >
              <RuleRuns :it-service-key="itServiceKey" :rule-id="rule.id" />
            </div>
          </article>
        </li>
      </ul>
      <p
        v-if="deleteRule.isError.value"
        role="alert"
        class="text-sm text-red-600 dark:text-red-400"
      >
        {{ t('common.deleteFailed') }}
      </p>
    </div>
  </QueryState>
</template>
