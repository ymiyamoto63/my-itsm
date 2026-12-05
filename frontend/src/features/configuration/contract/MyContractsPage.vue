<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { cardClass, emptyStateClass } from '@/shared/ui/classes'
import QueryState from '@/shared/ui/QueryState.vue'
import ContractPeriod from './ContractPeriod.vue'
import ContractTermsSummary from './ContractTermsSummary.vue'
import { useMyContracts } from './api'

const { t } = useI18n()
const contracts = useMyContracts()
</script>

<template>
  <section class="mx-auto max-w-5xl px-6 py-10">
    <h1 class="text-2xl font-bold">{{ t('contract.mine.title') }}</h1>
    <p class="mt-1 text-sm text-slate-500 dark:text-slate-400">{{ t('contract.mine.lead') }}</p>

    <QueryState :queries="[contracts]">
      <p v-if="contracts.data.value?.length === 0" :class="emptyStateClass">
        {{ t('contract.mine.empty') }}
      </p>
      <ul
        v-else-if="contracts.data.value"
        :aria-label="t('contract.mine.title')"
        :class="[cardClass, 'mt-6 divide-y divide-slate-100 dark:divide-slate-800']"
      >
        <li
          v-for="contract in contracts.data.value"
          :key="contract.id"
          class="flex flex-wrap items-center justify-between gap-x-4 gap-y-1 px-5 py-4"
        >
          <div class="min-w-0">
            <p class="font-medium break-words">{{ contract.service.name }}</p>
            <p class="text-xs text-slate-500 dark:text-slate-400">
              {{
                contract.party.kind === 'COMPANY'
                  ? t('contract.wholeCompany', { name: contract.party.name })
                  : contract.party.name
              }}
            </p>
            <ContractTermsSummary :contract="contract" detailed class="mt-1" />
          </div>
          <ContractPeriod :period="contract" class="text-sm" />
        </li>
      </ul>
    </QueryState>
  </section>
</template>
