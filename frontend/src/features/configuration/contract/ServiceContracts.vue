<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { HttpError } from '@/shared/api/http'
import { inputClass, primaryButtonClass } from '@/shared/ui/classes'
import EmptyState from '@/shared/ui/EmptyState.vue'
import QueryState from '@/shared/ui/QueryState.vue'
import { type Contract, useContractParties, useCreateContract, useServiceContracts } from './api'
import { localToday } from './contract-state'
import ContractItem from './ContractItem.vue'
import ContractTermsFields from './ContractTermsFields.vue'

const props = defineProps<{ serviceId: string }>()

const { t } = useI18n()
const contracts = useServiceContracts(() => props.serviceId)
const parties = useContractParties()
const create = useCreateContract()

const party = ref('')
const startsOn = ref(localToday())
const endsOn = ref('')
const planId = ref('')
const optionIds = ref<string[]>([])

const error = computed(() => {
  const failure = create.error.value
  if (failure === null) return null
  return failure instanceof HttpError && failure.detail !== undefined
    ? failure.detail
    : t('contract.failed')
})

function partyLabel(kind: Contract['party']['kind'], name: string) {
  return kind === 'COMPANY' ? t('contract.wholeCompany', { name }) : name
}

function add() {
  const chosen = parties.data.value?.find((candidate) => candidate.id === party.value)
  if (chosen === undefined) return
  create.mutate(
    {
      serviceId: props.serviceId,
      ...(chosen.kind === 'COMPANY' ? { companyId: chosen.id } : { organizationId: chosen.id }),
      startsOn: startsOn.value,
      endsOn: endsOn.value === '' ? null : endsOn.value,
      planId: planId.value,
      optionIds: optionIds.value,
    },
    {
      onSuccess: () => {
        party.value = ''
        endsOn.value = ''
        optionIds.value = []
      },
    },
  )
}
</script>

<template>
  <div class="space-y-3">
    <QueryState :queries="[contracts]">
      <EmptyState
        v-if="contracts.data.value?.length === 0"
        :message="t('contract.noneOfService')"
      />
      <div v-else>
        <p class="text-xs text-muted">{{ t('contract.ofService') }}</p>
        <ul class="mt-1 divide-y divide-line text-sm">
          <ContractItem
            v-for="contract in contracts.data.value"
            :key="contract.id"
            :contract="contract"
            :title="contract.party.name"
            :detail="t(`contract.kinds.${contract.party.kind}`)"
          />
        </ul>
      </div>
    </QueryState>
    <p v-if="error" role="alert" class="text-sm text-danger">{{ error }}</p>
    <form class="grid gap-2 sm:grid-cols-2" @submit.prevent="add">
      <select v-model="party" :aria-label="t('contract.party')" :class="inputClass">
        <option value="" disabled>{{ t('contract.pickParty') }}</option>
        <option v-for="candidate in parties.data.value" :key="candidate.id" :value="candidate.id">
          {{ partyLabel(candidate.kind, candidate.name) }}
        </option>
      </select>
      <div />
      <label class="space-y-1 text-xs font-medium">
        <span class="block">{{ t('contract.startsOn') }}</span>
        <input v-model="startsOn" type="date" required :class="inputClass" />
      </label>
      <label class="space-y-1 text-xs font-medium">
        <span class="block">{{ t('contract.endsOn') }}</span>
        <input v-model="endsOn" type="date" :min="startsOn" :class="inputClass" />
      </label>
      <ContractTermsFields
        v-model:plan-id="planId"
        v-model:option-ids="optionIds"
        :service-id="serviceId"
        class="sm:col-span-2"
      />
      <div class="sm:col-span-2">
        <button
          type="submit"
          :class="primaryButtonClass"
          :disabled="party === '' || planId === '' || startsOn === '' || create.isPending.value"
        >
          {{ t('contract.add') }}
        </button>
      </div>
    </form>
  </div>
</template>
