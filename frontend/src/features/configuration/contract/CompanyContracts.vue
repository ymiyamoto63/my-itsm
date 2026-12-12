<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { HttpError } from '@/shared/api/http'
import { inputClass, primaryButtonClass } from '@/shared/ui/classes'
import EmptyState from '@/shared/ui/EmptyState.vue'
import QueryState from '@/shared/ui/QueryState.vue'
import {
  type Contract,
  useCompanyContracts,
  useContractableServices,
  useCreateContract,
} from './api'
import { localToday } from './contract-state'
import ContractItem from './ContractItem.vue'
import ContractTermsFields from './ContractTermsFields.vue'

const props = defineProps<{
  companyId: string
  companyName: string
  organizations: { id: string; name: string }[]
}>()

const { t } = useI18n()
const contracts = useCompanyContracts(() => props.companyId)
const services = useContractableServices()
const create = useCreateContract()

const serviceId = ref('')
const party = ref('')
const startsOn = ref(localToday())
const endsOn = ref('')
const planId = ref('')
const optionIds = ref<string[]>([])

watch(serviceId, () => {
  optionIds.value = []
})

const parties = computed(() => [
  { value: '', label: t('contract.wholeCompany', { name: props.companyName }) },
  ...props.organizations.map((organization) => ({
    value: organization.id,
    label: organization.name,
  })),
])

const error = computed(() => {
  const failure = create.error.value
  if (failure === null) return null
  return failure instanceof HttpError && failure.detail !== undefined
    ? failure.detail
    : t('contract.failed')
})

function add() {
  create.mutate(
    {
      serviceId: serviceId.value,
      ...(party.value === '' ? { companyId: props.companyId } : { organizationId: party.value }),
      startsOn: startsOn.value,
      endsOn: endsOn.value === '' ? null : endsOn.value,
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
</script>

<template>
  <section class="space-y-3" :aria-label="t('contract.title')">
    <h2 class="text-base font-semibold">{{ t('contract.title') }}</h2>
    <p class="text-sm text-muted">{{ t('contract.lead') }}</p>
    <p v-if="error" role="alert" class="text-sm text-danger">{{ error }}</p>
    <QueryState :queries="[contracts]">
      <EmptyState v-if="contracts.data.value?.length === 0" :message="t('contract.none')" />
      <ul v-else class="divide-y divide-line text-sm">
        <ContractItem
          v-for="contract in contracts.data.value"
          :key="contract.id"
          :contract="contract"
          :title="contract.service.name"
          :detail="partyLabel(contract)"
        />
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
