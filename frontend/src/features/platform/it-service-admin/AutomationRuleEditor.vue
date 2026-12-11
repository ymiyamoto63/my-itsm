<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { workCategories, type RequestType } from '@/features/platform/it-service'
import { priorities } from '@/features/service-desk/request'
import { HttpError } from '@/shared/api/http'
import {
  cardClass,
  inputClass,
  primaryButtonClass,
  quietButtonClass,
  secondaryButtonClass,
} from '@/shared/ui/classes'
import {
  assigneePresences,
  chatServices,
  delayUnits,
  recipients,
  triggers,
  useSaveAutomationRule,
  type DelayUnit,
  type RuleInput,
} from './automation-api'
import {
  LONGEST_WAIT_HOURS,
  MAX_ACTIONS,
  MOST_BUSINESS_DAYS,
  actionTypes,
  amountOf,
  countsInUnits,
  isComplete,
  isTimed,
  labelsOf,
  newAction,
  toggle,
  trimmed,
  withAmount,
  withTrigger,
  withUnit,
  type ActionType,
} from './automation-draft'

const props = defineProps<{
  itServiceKey: string
  ruleId: string | null
  initial: RuleInput
  requestTypes: RequestType[]
  statuses: { id: string; name: string }[]
  staff: { id: string; displayName: string }[]
  teams: { id: string; name: string }[]
}>()
const emit = defineEmits<{ done: [] }>()

const { t } = useI18n()
const save = useSaveAutomationRule(() => props.itServiceKey)
const rule = ref<RuleInput>(JSON.parse(JSON.stringify(props.initial)) as RuleInput)
const labelText = ref(rule.value.conditions.labels.join(' '))
const firstStatus = computed(() => props.statuses[0]?.id ?? '')
const canSave = computed(() => isComplete(rule.value) && !save.isPending.value)
const saveError = computed(() => {
  const error = save.error.value
  if (error === null) return null
  return error instanceof HttpError && error.detail !== undefined
    ? error.detail
    : t('common.saveFailed')
})

function changeType(position: number, type: ActionType) {
  rule.value.actions[position] = newAction(type, firstStatus.value)
}

function submit() {
  save.mutate(
    { id: props.ruleId, input: trimmed(rule.value) },
    {
      onSuccess: () => {
        emit('done')
      },
    },
  )
}
</script>

<template>
  <form :class="[cardClass, 'space-y-6 p-5']" @submit.prevent="submit">
    <div class="grid gap-4 sm:grid-cols-[minmax(0,1fr)_auto] sm:items-end">
      <div class="space-y-1.5">
        <label for="rule-name" class="block text-sm font-medium">
          {{ t('itServiceAdmin.automation.name') }}
        </label>
        <input id="rule-name" v-model="rule.name" maxlength="100" :class="inputClass" />
      </div>
      <label class="flex items-center gap-2 pb-2 text-sm font-medium">
        <input v-model="rule.enabled" type="checkbox" class="size-4" />
        {{ t('itServiceAdmin.automation.enabled') }}
      </label>
    </div>

    <fieldset class="space-y-2">
      <legend class="text-sm font-semibold">{{ t('itServiceAdmin.automation.when') }}</legend>
      <div class="flex flex-wrap gap-2">
        <label
          v-for="trigger in triggers"
          :key="trigger"
          :class="[
            'flex cursor-pointer items-center gap-2 rounded-lg border px-3 py-2 text-sm',
            rule.trigger === trigger ? 'border-primary bg-primary-soft' : 'border-line-strong',
          ]"
        >
          <input
            type="radio"
            name="trigger"
            :value="trigger"
            :checked="rule.trigger === trigger"
            class="size-4"
            @change="rule = withTrigger(rule, trigger)"
          />
          {{ t(`itServiceAdmin.automation.triggers.${trigger}`) }}
        </label>
      </div>
      <div v-if="isTimed(rule.trigger)" class="space-y-1.5 pt-2">
        <label for="rule-wait" class="block text-sm font-medium">
          {{ t(`itServiceAdmin.automation.waitHours.${rule.trigger}`) }}
        </label>
        <div class="flex flex-wrap items-center gap-2">
          <input
            id="rule-wait"
            :value="amountOf(rule)"
            type="number"
            min="0"
            :step="rule.delayUnit === 'BUSINESS_DAYS' ? 1 : 'any'"
            :class="[inputClass, 'max-w-32']"
            @input="rule = withAmount(rule, ($event.target as HTMLInputElement).value)"
          />
          <select
            v-if="countsInUnits(rule.trigger)"
            :value="rule.delayUnit"
            :aria-label="t('itServiceAdmin.automation.delayUnit')"
            :class="[inputClass, 'max-w-48']"
            @change="rule = withUnit(rule, ($event.target as HTMLSelectElement).value as DelayUnit)"
          >
            <option v-for="unit in delayUnits" :key="unit" :value="unit">
              {{ t(`itServiceAdmin.automation.delayUnits.${unit}`) }}
            </option>
          </select>
          <span v-else class="text-sm">{{
            t('itServiceAdmin.automation.delayUnits.MINUTES')
          }}</span>
        </div>
        <p class="text-xs text-muted">
          {{
            t('itServiceAdmin.automation.waitHint', {
              longest: LONGEST_WAIT_HOURS,
              days: MOST_BUSINESS_DAYS,
            })
          }}
        </p>
      </div>
    </fieldset>

    <fieldset class="space-y-3">
      <legend class="text-sm font-semibold">
        {{ t('itServiceAdmin.automation.conditions') }}
      </legend>
      <p class="text-xs text-muted">
        {{ t('itServiceAdmin.automation.conditionsLead') }}
      </p>
      <div v-if="requestTypes.length > 0" class="space-y-1.5">
        <p class="text-sm font-medium">{{ t('itServiceAdmin.automation.requestTypes') }}</p>
        <div class="flex flex-wrap gap-x-4 gap-y-1">
          <label
            v-for="type in requestTypes"
            :key="type.id"
            class="flex items-center gap-1.5 text-sm"
          >
            <input
              type="checkbox"
              class="size-4"
              :checked="rule.conditions.requestTypes.includes(type.id)"
              @change="rule.conditions.requestTypes = toggle(rule.conditions.requestTypes, type.id)"
            />
            {{ type.name }}
          </label>
        </div>
      </div>
      <div class="space-y-1.5">
        <p class="text-sm font-medium">{{ t('itServiceAdmin.automation.priorities') }}</p>
        <div class="flex flex-wrap gap-x-4 gap-y-1">
          <label
            v-for="priority in priorities"
            :key="priority"
            class="flex items-center gap-1.5 text-sm"
          >
            <input
              type="checkbox"
              class="size-4"
              :checked="rule.conditions.priorities.includes(priority)"
              @change="rule.conditions.priorities = toggle(rule.conditions.priorities, priority)"
            />
            {{ t(`request.priority.${priority}`) }}
          </label>
        </div>
      </div>
      <div class="space-y-1.5">
        <p class="text-sm font-medium">{{ t('itServiceAdmin.automation.statuses') }}</p>
        <div class="flex flex-wrap gap-x-4 gap-y-1">
          <label
            v-for="status in statuses"
            :key="status.id"
            class="flex items-center gap-1.5 text-sm"
          >
            <input
              type="checkbox"
              class="size-4"
              :checked="rule.conditions.statuses.includes(status.id)"
              @change="rule.conditions.statuses = toggle(rule.conditions.statuses, status.id)"
            />
            {{ status.name }}
          </label>
        </div>
      </div>
      <div class="space-y-1.5">
        <p class="text-sm font-medium">{{ t('itServiceAdmin.automation.workCategories') }}</p>
        <div class="flex flex-wrap gap-x-4 gap-y-1">
          <label
            v-for="category in workCategories"
            :key="category"
            class="flex items-center gap-1.5 text-sm"
          >
            <input
              type="checkbox"
              class="size-4"
              :checked="rule.conditions.workCategories.includes(category)"
              @change="
                rule.conditions.workCategories = toggle(rule.conditions.workCategories, category)
              "
            />
            {{ t(`request.workCategory.${category}`) }}
          </label>
        </div>
      </div>
      <label class="block space-y-1.5">
        <span class="text-sm font-medium">{{ t('itServiceAdmin.automation.labels') }}</span>
        <input
          v-model="labelText"
          type="text"
          :class="inputClass"
          :placeholder="t('itServiceAdmin.automation.labelsHint')"
          @input="rule.conditions.labels = labelsOf(labelText)"
        />
      </label>
      <label class="block space-y-1.5">
        <span class="text-sm font-medium">{{ t('itServiceAdmin.automation.assignee') }}</span>
        <select v-model="rule.conditions.assignee" :class="inputClass">
          <option v-for="presence in assigneePresences" :key="presence" :value="presence">
            {{ t(`itServiceAdmin.automation.assigneePresences.${presence}`) }}
          </option>
        </select>
      </label>
    </fieldset>

    <fieldset class="space-y-3">
      <legend class="text-sm font-semibold">{{ t('itServiceAdmin.automation.then') }}</legend>
      <ol class="space-y-3">
        <li
          v-for="(action, position) in rule.actions"
          :key="position"
          class="space-y-2 rounded-xl border border-line p-3"
        >
          <div class="flex items-center gap-2">
            <select
              :value="action.type"
              :aria-label="t('itServiceAdmin.automation.actionKind', { position: position + 1 })"
              :class="[inputClass, 'sm:max-w-56']"
              @change="
                changeType(position, ($event.target as HTMLSelectElement).value as ActionType)
              "
            >
              <option v-for="type in actionTypes" :key="type" :value="type">
                {{ t(`itServiceAdmin.automation.actions.${type}`) }}
              </option>
            </select>
            <select
              v-if="action.type === 'ASSIGN'"
              v-model="action.assignee"
              :aria-label="t('itServiceAdmin.automation.actions.ASSIGN')"
              :class="inputClass"
            >
              <option :value="null">{{ t('itServiceAdmin.automation.unassigned') }}</option>
              <option v-for="member in staff" :key="member.id" :value="member.id">
                {{ member.displayName }}
              </option>
            </select>
            <select
              v-else-if="action.type === 'SET_PRIORITY'"
              v-model="action.priority"
              :aria-label="t('itServiceAdmin.automation.actions.SET_PRIORITY')"
              :class="inputClass"
            >
              <option v-for="priority in priorities" :key="priority" :value="priority">
                {{ t(`request.priority.${priority}`) }}
              </option>
            </select>
            <select
              v-else-if="action.type === 'MOVE_TO'"
              v-model="action.status"
              :aria-label="t('itServiceAdmin.automation.actions.MOVE_TO')"
              :class="inputClass"
            >
              <option v-for="status in statuses" :key="status.id" :value="status.id">
                {{ status.name }}
              </option>
            </select>
            <input
              v-else-if="action.type === 'ADD_LABEL' || action.type === 'REMOVE_LABEL'"
              v-model="action.label"
              type="text"
              maxlength="50"
              :aria-label="t(`itServiceAdmin.automation.actions.${action.type}`)"
              :class="inputClass"
            />
            <select
              v-else-if="action.type === 'HAND_OVER'"
              v-model="action.team"
              :aria-label="t('itServiceAdmin.automation.actions.HAND_OVER')"
              :class="inputClass"
            >
              <option value="" disabled>{{ t('itServiceAdmin.automation.chooseTeam') }}</option>
              <option v-for="team in teams" :key="team.id" :value="team.id">
                {{ team.name }}
              </option>
            </select>
            <button
              type="button"
              :class="[quietButtonClass, 'ml-auto shrink-0']"
              :disabled="rule.actions.length === 1"
              @click="rule.actions.splice(position, 1)"
            >
              {{ t('itServiceAdmin.automation.removeAction') }}
            </button>
          </div>
          <template v-if="action.type === 'NOTIFY'">
            <div class="grid gap-2 sm:grid-cols-[12rem_minmax(0,1fr)]">
              <select
                v-model="action.recipient"
                :aria-label="t('itServiceAdmin.automation.mailRecipient')"
                :class="inputClass"
              >
                <option v-for="recipient in recipients" :key="recipient" :value="recipient">
                  {{ t(`itServiceAdmin.automation.recipients.${recipient}`) }}
                </option>
              </select>
              <input
                v-if="action.recipient === 'ADDRESS'"
                v-model="action.address"
                type="email"
                placeholder="team@example.com"
                :aria-label="t('itServiceAdmin.automation.mailAddress')"
                :class="inputClass"
              />
            </div>
            <input
              v-model="action.subject"
              maxlength="200"
              :aria-label="t('itServiceAdmin.automation.mailSubject')"
              :placeholder="t('itServiceAdmin.automation.mailSubject')"
              :class="inputClass"
            />
            <textarea
              v-model="action.body"
              rows="3"
              maxlength="10000"
              :aria-label="t('itServiceAdmin.automation.mailBody')"
              :class="inputClass"
            />
            <p class="text-xs text-muted">
              {{ t('itServiceAdmin.automation.mailHint') }}
            </p>
          </template>
          <template v-if="action.type === 'WEBHOOK'">
            <input
              v-model="action.url"
              type="url"
              maxlength="2000"
              placeholder="https://hooks.example.com/desk"
              :aria-label="t('itServiceAdmin.automation.webhookUrl')"
              :class="inputClass"
            />
            <p class="text-xs text-muted">
              {{ t('itServiceAdmin.automation.webhookHint') }}
            </p>
          </template>
          <template v-if="action.type === 'CHAT'">
            <div class="grid gap-2 sm:grid-cols-[10rem_minmax(0,1fr)]">
              <select
                v-model="action.service"
                :aria-label="t('itServiceAdmin.automation.chatService')"
                :class="inputClass"
              >
                <option v-for="service in chatServices" :key="service" :value="service">
                  {{ t(`itServiceAdmin.automation.chatServices.${service}`) }}
                </option>
              </select>
              <input
                v-model="action.url"
                type="url"
                maxlength="2000"
                :placeholder="
                  action.service === 'SLACK'
                    ? 'https://hooks.slack.com/services/...'
                    : 'https://....logic.azure.com/workflows/...'
                "
                :aria-label="t('itServiceAdmin.automation.chatUrl')"
                :class="inputClass"
              />
            </div>
            <textarea
              v-model="action.message"
              rows="2"
              maxlength="2000"
              :aria-label="t('itServiceAdmin.automation.chatMessage')"
              :placeholder="t('itServiceAdmin.automation.chatMessage')"
              :class="inputClass"
            />
            <p class="text-xs text-muted">
              {{ t(`itServiceAdmin.automation.chatHint.${action.service}`) }}
            </p>
          </template>
          <template v-if="action.type === 'COMMENT'">
            <textarea
              v-model="action.body"
              rows="3"
              maxlength="10000"
              :aria-label="t('itServiceAdmin.automation.commentBody')"
              :class="inputClass"
            />
            <label class="flex items-center gap-2 text-sm">
              <input v-model="action.internal" type="checkbox" class="size-4" />
              {{ t('itServiceAdmin.automation.internalComment') }}
            </label>
          </template>
        </li>
      </ol>
      <button
        type="button"
        :class="secondaryButtonClass"
        :disabled="rule.actions.length >= MAX_ACTIONS"
        @click="rule.actions.push(newAction('COMMENT', firstStatus))"
      >
        {{ t('itServiceAdmin.automation.addAction') }}
      </button>
    </fieldset>

    <div class="flex flex-wrap items-center gap-3">
      <button type="submit" :class="primaryButtonClass" :disabled="!canSave">
        {{ t('itServiceAdmin.automation.save') }}
      </button>
      <button type="button" :class="secondaryButtonClass" @click="emit('done')">
        {{ t('itServiceAdmin.automation.cancel') }}
      </button>
      <p v-if="saveError !== null" role="alert" class="text-sm text-danger">{{ saveError }}</p>
    </div>
  </form>
</template>
