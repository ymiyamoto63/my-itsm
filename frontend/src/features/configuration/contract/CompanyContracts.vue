<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { HttpError } from '@/shared/api/http'
import {
  inlineInputClass,
  inputClass,
  primaryButtonClass,
  quietButtonClass,
  secondaryButtonClass,
} from '@/shared/ui/classes'
import EmptyState from '@/shared/ui/EmptyState.vue'
import QueryState from '@/shared/ui/QueryState.vue'
import {
  type Contract,
  type Period,
  type Terms,
  useChangeContract,
  useChangeTerms,
  useCompanyContracts,
  useContractableServices,
  useCreateContract,
  useDeleteContract,
} from './api'
import { localToday } from './contract-state'
import ContractPeriod from './ContractPeriod.vue'
import ContractTermsFields from './ContractTermsFields.vue'
import ContractTermsSummary from './ContractTermsSummary.vue'
import { confirmAction } from '@/shared/ui/confirm'
import { notify } from '@/shared/ui/toast'

const props = defineProps<{
  companyId: string
  companyName: string
  organizations: { id: string; name: string }[]
}>()

const { t } = useI18n()
const contracts = useCompanyContracts(() => props.companyId)
const services = useContractableServices()
const create = useCreateContract()
const change = useChangeContract()
const changeTerms = useChangeTerms()
const deletion = useDeleteContract()

const serviceId = ref('')
const party = ref('')
const startsOn = ref(localToday())
const endsOn = ref('')
const planId = ref('')
const optionIds = ref<string[]>([])
const editing = ref<string>()
const editingTerms = ref<string>()
const editedTerms = ref<Terms>({ planId: '', optionIds: [] })

watch(serviceId, () => {
  optionIds.value = []
})
const editedStart = ref('')
const editedEnd = ref('')

const parties = computed(() => [
  { value: '', label: t('contract.wholeCompany', { name: props.companyName }) },
  ...props.organizations.map((organization) => ({
    value: organization.id,
    label: organization.name,
  })),
])

const error = computed(() => {
  const failure =
    create.error.value ?? change.error.value ?? changeTerms.error.value ?? deletion.error.value
  if (failure === null) return null
  return failure instanceof HttpError && failure.detail !== undefined
    ? failure.detail
    : t('contract.failed')
})

function periodOf(start: string, end: string): Period {
  return { startsOn: start, endsOn: end === '' ? null : end }
}

function add() {
  create.mutate(
    {
      serviceId: serviceId.value,
      ...(party.value === '' ? { companyId: props.companyId } : { organizationId: party.value }),
      ...periodOf(startsOn.value, endsOn.value),
      planId: planId.value,
      optionIds: optionIds.value,
    },
    {
      onSuccess: () => {
        serviceId.value = ''
        endsOn.value = ''
        optionIds.value = []
      },
    },
  )
}

function partyLabel(contract: Contract) {
  return contract.party.kind === 'COMPANY'
    ? t('contract.wholeCompany', { name: contract.party.name })
    : contract.party.name
}

function startEditingTerms(contract: Contract) {
  editing.value = undefined
  editingTerms.value = contract.id
  editedTerms.value = {
    planId: contract.plan.id,
    optionIds: contract.options.filter((option) => option.added).map((option) => option.id),
  }
}

function saveTerms(contract: Contract) {
  changeTerms.mutate(
    { id: contract.id, terms: editedTerms.value },
    {
      onSuccess: () => {
        editingTerms.value = undefined
      },
    },
  )
}

function startEditing(contract: Contract) {
  editingTerms.value = undefined
  editing.value = contract.id
  editedStart.value = contract.startsOn
  editedEnd.value = contract.endsOn ?? ''
}

function save(contract: Contract) {
  change.mutate(
    { id: contract.id, period: periodOf(editedStart.value, editedEnd.value) },
    {
      onSuccess: () => {
        editing.value = undefined
      },
    },
  )
}

async function remove(contract: Contract) {
  const confirmed = await confirmAction({
    message: t('contract.deleteConfirm', { name: contract.service.name }),
    action: t('common.delete'),
    destructive: true,
  })
  if (!confirmed) return
  deletion.mutate(contract.id, {
    onSuccess: () => {
      notify(t('common.deleted', { name: contract.service.name }))
    },
  })
}
</script>

<template>
  <section class="space-y-3" :aria-label="t('contract.title')">
    <h2 class="text-base font-semibold">{{ t('contract.title') }}</h2>
    <p class="text-sm text-slate-500 dark:text-slate-400">{{ t('contract.lead') }}</p>
    <p v-if="error" role="alert" class="text-sm text-red-600 dark:text-red-400">{{ error }}</p>
    <QueryState :queries="[contracts]">
      <EmptyState v-if="contracts.data.value?.length === 0" :message="t('contract.none')" />
      <ul v-else class="divide-y divide-slate-200 text-sm dark:divide-slate-700">
        <li v-for="contract in contracts.data.value" :key="contract.id" class="space-y-2 py-2">
          <div class="flex flex-wrap items-center gap-x-3 gap-y-1">
            <span class="font-medium">{{ contract.service.name }}</span>
            <span class="text-slate-500 dark:text-slate-400">{{ partyLabel(contract) }}</span>
            <ContractPeriod :period="contract" class="ml-auto" />
            <button
              type="button"
              :class="quietButtonClass"
              :aria-label="t('contract.changeTermsLabel', { name: contract.service.name })"
              @click="startEditingTerms(contract)"
            >
              {{ t('contract.changeTerms') }}
            </button>
            <button
              type="button"
              :class="quietButtonClass"
              :aria-label="t('contract.changeLabel', { name: contract.service.name })"
              @click="startEditing(contract)"
            >
              {{ t('contract.change') }}
            </button>
            <button
              type="button"
              :class="quietButtonClass"
              :aria-label="t('contract.deleteLabel', { name: contract.service.name })"
              :disabled="deletion.isPending.value"
              @click="remove(contract)"
            >
              {{ t('contract.delete') }}
            </button>
          </div>
          <ContractTermsSummary :contract="contract" />
          <form
            v-if="editingTerms === contract.id"
            class="space-y-2"
            @submit.prevent="saveTerms(contract)"
          >
            <ContractTermsFields
              v-model:plan-id="editedTerms.planId"
              v-model:option-ids="editedTerms.optionIds"
              :service-id="contract.service.id"
            />
            <div class="flex gap-2">
              <button
                type="submit"
                :class="secondaryButtonClass"
                :disabled="editedTerms.planId === '' || changeTerms.isPending.value"
              >
                {{ t('contract.save') }}
              </button>
              <button type="button" :class="quietButtonClass" @click="editingTerms = undefined">
                {{ t('contract.cancel') }}
              </button>
            </div>
          </form>
          <form
            v-if="editing === contract.id"
            class="flex flex-wrap items-end gap-2"
            @submit.prevent="save(contract)"
          >
            <label class="space-y-1 text-xs font-medium">
              <span class="block">{{ t('contract.startsOn') }}</span>
              <input v-model="editedStart" type="date" required :class="inlineInputClass" />
            </label>
            <label class="space-y-1 text-xs font-medium">
              <span class="block">{{ t('contract.endsOn') }}</span>
              <input v-model="editedEnd" type="date" :min="editedStart" :class="inlineInputClass" />
            </label>
            <button
              type="submit"
              :class="secondaryButtonClass"
              :disabled="editedStart === '' || change.isPending.value"
            >
              {{ t('contract.save') }}
            </button>
            <button type="button" :class="quietButtonClass" @click="editing = undefined">
              {{ t('contract.cancel') }}
            </button>
          </form>
        </li>
      </ul>
    </QueryState>
    <form class="grid gap-2 sm:grid-cols-2" @submit.prevent="add">
      <select v-model="serviceId" :aria-label="t('contract.service')" :class="inputClass">
        <option value="" disabled>{{ t('contract.pickService') }}</option>
        <option v-for="service in services.data.value" :key="service.id" :value="service.id">
          {{ service.name }}
        </option>
      </select>
      <select v-model="party" :aria-label="t('contract.party')" :class="inputClass">
        <option v-for="option in parties" :key="option.value" :value="option.value">
          {{ option.label }}
        </option>
      </select>
      <label class="space-y-1 text-xs font-medium">
        <span class="block">{{ t('contract.startsOn') }}</span>
        <input v-model="startsOn" type="date" required :class="inputClass" />
      </label>
      <label class="space-y-1 text-xs font-medium">
        <span class="block">{{ t('contract.endsOn') }}</span>
        <input v-model="endsOn" type="date" :min="startsOn" :class="inputClass" />
      </label>
      <ContractTermsFields
        v-if="serviceId !== ''"
        :key="serviceId"
        v-model:plan-id="planId"
        v-model:option-ids="optionIds"
        :service-id="serviceId"
        class="sm:col-span-2"
      />
      <div class="sm:col-span-2">
        <button
          type="submit"
          :class="primaryButtonClass"
          :disabled="serviceId === '' || planId === '' || startsOn === '' || create.isPending.value"
        >
          {{ t('contract.add') }}
        </button>
      </div>
    </form>
  </section>
</template>
