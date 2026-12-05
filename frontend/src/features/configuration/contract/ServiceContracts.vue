<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { emptyStateClass } from '@/shared/ui/classes'
import QueryState from '@/shared/ui/QueryState.vue'
import { useServiceContracts } from './api'
import ContractPeriod from './ContractPeriod.vue'
import ContractTermsSummary from './ContractTermsSummary.vue'

const props = defineProps<{ serviceId: string }>()

const { t } = useI18n()
const contracts = useServiceContracts(() => props.serviceId)
</script>

<template>
  <QueryState :queries="[contracts]">
    <p v-if="contracts.data.value?.length === 0" :class="[emptyStateClass, 'mt-0']">
      {{ t('contract.noneOfService') }}
    </p>
    <div v-else>
      <p class="text-xs text-slate-500 dark:text-slate-400">{{ t('contract.ofService') }}</p>
      <ul class="mt-1 divide-y divide-slate-200 text-sm dark:divide-slate-700">
        <li
          v-for="contract in contracts.data.value"
          :key="contract.id"
          class="flex flex-wrap items-center justify-between gap-2 py-1.5"
        >
          <span>
            {{ contract.party.name }}
            <span class="text-xs text-slate-500 dark:text-slate-400">
              ({{ t(`contract.kinds.${contract.party.kind}`) }})
            </span>
            <ContractTermsSummary :contract="contract" />
          </span>
          <ContractPeriod :period="contract" />
        </li>
      </ul>
    </div>
  </QueryState>
</template>
