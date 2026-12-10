<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { HttpError } from '@/shared/api/http'
import QueryState from '@/shared/ui/QueryState.vue'
import { quietButtonClass, secondaryButtonClass } from '@/shared/ui/classes'
import {
  MAX_OPTIONS,
  MAX_PLANS,
  moved,
  useDeleteOption,
  useDeletePlan,
  useOffering,
  useReorderPlans,
  useSaveOption,
  useSavePlan,
  type Plan,
  type PlanBody,
  type ServiceOption,
} from './offering-api'
import OfferingItemForm from './OfferingItemForm.vue'
import { confirmAction } from '@/shared/ui/confirm'
import { notify } from '@/shared/ui/toast'

const props = defineProps<{ serviceId: string; serviceName: string; editable: boolean }>()

interface Editing {
  kind: 'plan' | 'option'
  id: string | null
}

const { t } = useI18n()
const offering = useOffering(() => props.serviceId)
const savePlan = useSavePlan(() => props.serviceId)
const deletePlan = useDeletePlan(() => props.serviceId)
const reorder = useReorderPlans(() => props.serviceId)
const saveOption = useSaveOption(() => props.serviceId)
const deleteOption = useDeleteOption(() => props.serviceId)
const editing = ref<Editing | null>(null)
const plans = computed(() => offering.data.value?.plans ?? [])
const options = computed(() => offering.data.value?.options ?? [])
const busy = computed(
  () => deletePlan.isPending.value || deleteOption.isPending.value || reorder.isPending.value,
)

function failure(error: Error | null): string | null {
  if (error === null) return null
  return error instanceof HttpError && error.status === 409
    ? t('serviceCatalog.offering.nameTaken')
    : t('serviceCatalog.failed')
}

const listError = computed(() => {
  if (reorder.isError.value) return t('serviceCatalog.failed')
  const error = deletePlan.error.value ?? deleteOption.error.value
  if (error === null) return null
  if (!(error instanceof HttpError) || error.status !== 409) return t('serviceCatalog.failed')
  return deletePlan.error.value
    ? t('serviceCatalog.offering.lastPlan')
    : t('serviceCatalog.offering.optionInUse')
})

function optionNames(plan: Plan): string {
  return options.value
    .filter((option) => plan.optionIds.includes(option.id))
    .map((option) => option.name)
    .join('、')
}

function namesOtherThan(items: { id: string; name: string }[], id: string | null): string[] {
  return items.filter((item) => item.id !== id).map((item) => item.name.toLowerCase())
}

function start(kind: Editing['kind'], id: string | null) {
  savePlan.reset()
  saveOption.reset()
  editing.value = { kind, id }
}

function isEditing(kind: Editing['kind'], id: string | null): boolean {
  return editing.value?.kind === kind && editing.value.id === id
}

function bodyOfPlan(plan: Plan | null): PlanBody {
  return plan === null
    ? { name: '', description: '', optionIds: [], availabilityTarget: null }
    : {
        name: plan.name,
        description: plan.description,
        optionIds: plan.optionIds,
        availabilityTarget: plan.availabilityTarget,
      }
}

function bodyOfOption(option: ServiceOption | null): PlanBody {
  return option === null
    ? { name: '', description: '', optionIds: [], availabilityTarget: null }
    : {
        name: option.name,
        description: option.description,
        optionIds: [],
        availabilityTarget: null,
      }
}

const done = { onSuccess: () => (editing.value = null) }

function submitPlan(id: string | null, body: PlanBody) {
  savePlan.mutate({ id, body }, done)
}

function submitOption(id: string | null, body: PlanBody) {
  saveOption.mutate({ id, body: { name: body.name, description: body.description } }, done)
}

function move(index: number, step: -1 | 1) {
  deletePlan.reset()
  deleteOption.reset()
  reorder.mutate(
    moved(
      plans.value.map((plan) => plan.id),
      index,
      step,
    ),
  )
}

async function removePlan(plan: Plan) {
  const confirmed = await confirmAction({
    message: t('serviceCatalog.offering.deletePlanConfirm', { name: plan.name }),
    action: t('common.delete'),
    destructive: true,
  })
  if (!confirmed) return
  deleteOption.reset()
  reorder.reset()
  deletePlan.mutate(plan.id, {
    onSuccess: () => {
      notify(t('common.deleted', { name: plan.name }))
    },
  })
}

async function removeOption(option: ServiceOption) {
  const confirmed = await confirmAction({
    message: t('serviceCatalog.offering.deleteOptionConfirm', { name: option.name }),
    action: t('common.delete'),
    destructive: true,
  })
  if (!confirmed) return
  deletePlan.reset()
  reorder.reset()
  deleteOption.mutate(option.id, {
    onSuccess: () => {
      notify(t('common.deleted', { name: option.name }))
    },
  })
}
</script>

<template>
  <QueryState :queries="[offering]">
    <div class="space-y-4 rounded-xl bg-sunken/50 p-3 text-sm">
      <section :aria-label="t('serviceCatalog.offering.plansOf', { name: serviceName })">
        <h4 class="text-xs font-semibold text-muted">
          {{ t('serviceCatalog.offering.plans') }}
        </h4>
        <p class="text-xs text-muted">
          {{ t('serviceCatalog.offering.plansLead') }}
        </p>
        <ol class="mt-2 space-y-2">
          <li v-for="(plan, index) in plans" :key="plan.id" class="rounded-lg bg-surface p-3">
            <OfferingItemForm
              v-if="isEditing('plan', plan.id)"
              :initial="bodyOfPlan(plan)"
              :choices="options"
              :taken-names="namesOtherThan(plans, plan.id)"
              :saving="savePlan.isPending.value"
              :error="failure(savePlan.error.value)"
              @save="(body) => submitPlan(plan.id, body)"
              @cancel="editing = null"
            />
            <div v-else class="flex flex-wrap items-start gap-2">
              <div class="min-w-0 flex-1">
                <p class="font-medium break-words">
                  <span class="mr-1 text-xs text-muted">
                    {{ t('serviceCatalog.offering.rank', { rank: index + 1 }) }}
                  </span>
                  {{ plan.name }}
                </p>
                <p
                  v-if="plan.description"
                  class="mt-0.5 break-words whitespace-pre-line text-secondary"
                >
                  {{ plan.description }}
                </p>
                <p v-if="plan.optionIds.length > 0" class="mt-0.5 text-xs text-muted">
                  {{ t('serviceCatalog.offering.includes', { names: optionNames(plan) }) }}
                </p>
                <p v-if="plan.availabilityTarget !== null" class="mt-0.5 text-xs text-muted">
                  {{ t('serviceCatalog.offering.targets', { percent: plan.availabilityTarget }) }}
                </p>
              </div>
              <template v-if="editable">
                <button
                  type="button"
                  :class="quietButtonClass"
                  :disabled="busy || index === 0"
                  :aria-label="t('serviceCatalog.offering.lower', { name: plan.name })"
                  @click="move(index, -1)"
                >
                  {{ t('serviceCatalog.offering.toLower') }}
                </button>
                <button
                  type="button"
                  :class="quietButtonClass"
                  :disabled="busy || index === plans.length - 1"
                  :aria-label="t('serviceCatalog.offering.higher', { name: plan.name })"
                  @click="move(index, 1)"
                >
                  {{ t('serviceCatalog.offering.toHigher') }}
                </button>
                <button
                  type="button"
                  :class="quietButtonClass"
                  :aria-label="t('serviceCatalog.editLabel', { name: plan.name })"
                  @click="start('plan', plan.id)"
                >
                  {{ t('serviceCatalog.edit') }}
                </button>
                <button
                  type="button"
                  :class="quietButtonClass"
                  :disabled="busy || plans.length === 1"
                  :aria-label="t('serviceCatalog.deleteLabel', { name: plan.name })"
                  @click="removePlan(plan)"
                >
                  {{ t('serviceCatalog.delete') }}
                </button>
              </template>
            </div>
          </li>
        </ol>
        <div v-if="editable" class="mt-2">
          <div v-if="isEditing('plan', null)" class="rounded-lg bg-surface p-3">
            <OfferingItemForm
              :initial="bodyOfPlan(null)"
              :choices="options"
              :taken-names="namesOtherThan(plans, null)"
              :saving="savePlan.isPending.value"
              :error="failure(savePlan.error.value)"
              @save="(body) => submitPlan(null, body)"
              @cancel="editing = null"
            />
          </div>
          <button
            v-else-if="plans.length < MAX_PLANS"
            type="button"
            :class="secondaryButtonClass"
            @click="start('plan', null)"
          >
            {{ t('serviceCatalog.offering.addPlan') }}
          </button>
        </div>
      </section>
      <section :aria-label="t('serviceCatalog.offering.optionsOf', { name: serviceName })">
        <h4 class="text-xs font-semibold text-muted">
          {{ t('serviceCatalog.offering.options') }}
        </h4>
        <p class="text-xs text-muted">
          {{ t('serviceCatalog.offering.optionsLead') }}
        </p>
        <p v-if="options.length === 0" class="mt-2 text-muted">
          {{ t('serviceCatalog.offering.noOptions') }}
        </p>
        <ul class="mt-2 space-y-2">
          <li v-for="option in options" :key="option.id" class="rounded-lg bg-surface p-3">
            <OfferingItemForm
              v-if="isEditing('option', option.id)"
              :initial="bodyOfOption(option)"
              :taken-names="namesOtherThan(options, option.id)"
              :saving="saveOption.isPending.value"
              :error="failure(saveOption.error.value)"
              @save="(body) => submitOption(option.id, body)"
              @cancel="editing = null"
            />
            <div v-else class="flex flex-wrap items-start gap-2">
              <div class="min-w-0 flex-1">
                <p class="font-medium break-words">{{ option.name }}</p>
                <p
                  v-if="option.description"
                  class="mt-0.5 break-words whitespace-pre-line text-secondary"
                >
                  {{ option.description }}
                </p>
              </div>
              <template v-if="editable">
                <button
                  type="button"
                  :class="quietButtonClass"
                  :aria-label="t('serviceCatalog.editLabel', { name: option.name })"
                  @click="start('option', option.id)"
                >
                  {{ t('serviceCatalog.edit') }}
                </button>
                <button
                  type="button"
                  :class="quietButtonClass"
                  :disabled="busy"
                  :aria-label="t('serviceCatalog.deleteLabel', { name: option.name })"
                  @click="removeOption(option)"
                >
                  {{ t('serviceCatalog.delete') }}
                </button>
              </template>
            </div>
          </li>
        </ul>
        <div v-if="editable" class="mt-2">
          <div v-if="isEditing('option', null)" class="rounded-lg bg-surface p-3">
            <OfferingItemForm
              :initial="bodyOfOption(null)"
              :taken-names="namesOtherThan(options, null)"
              :saving="saveOption.isPending.value"
              :error="failure(saveOption.error.value)"
              @save="(body) => submitOption(null, body)"
              @cancel="editing = null"
            />
          </div>
          <button
            v-else-if="options.length < MAX_OPTIONS"
            type="button"
            :class="secondaryButtonClass"
            @click="start('option', null)"
          >
            {{ t('serviceCatalog.offering.addOption') }}
          </button>
        </div>
      </section>
      <p v-if="listError" role="alert" class="text-sm text-danger">
        {{ listError }}
      </p>
    </div>
  </QueryState>
</template>
