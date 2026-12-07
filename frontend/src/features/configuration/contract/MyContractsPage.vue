<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { cardClass } from '@/shared/ui/classes'
import EmptyState from '@/shared/ui/EmptyState.vue'
import QueryState from '@/shared/ui/QueryState.vue'
import ContractPeriod from './ContractPeriod.vue'
import ContractTermsSummary from './ContractTermsSummary.vue'
import { useMyContracts } from './api'

const { t } = useI18n()
const contracts = useMyContracts()
import AppPage from '@/shared/ui/AppPage.vue'
</script>

<template>
  <AppPage :title="t('contract.mine.title')" :lead="t('contract.mine.lead')"
    ><QueryState :queries="[contracts]">
      <EmptyState
        v-if="contracts.data.value?.length === 0"
        class="mt-6"
        :message="t('contract.mine.empty')"
      />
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
  </AppPage>
</template>
