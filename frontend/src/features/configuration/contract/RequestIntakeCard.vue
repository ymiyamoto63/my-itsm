<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { cardClass } from '@/shared/ui/classes'
import QueryState from '@/shared/ui/QueryState.vue'
import ContractPeriod from './ContractPeriod.vue'
import { useRequestIntake } from './api'

const props = defineProps<{ requestKey: string }>()

const { t } = useI18n()
const intake = useRequestIntake(() => props.requestKey)
</script>

<template>
  <section :class="[cardClass, 'p-4']" :aria-labelledby="`intake-${requestKey}`">
    <h2 :id="`intake-${requestKey}`" class="text-sm font-semibold">
      {{ t('contract.intake.title') }}
    </h2>
    <QueryState :queries="[intake]">
      <template v-if="intake.data.value">
        <p
          v-if="intake.data.value.service === null"
          class="mt-2 text-sm text-slate-500 dark:text-slate-400"
        >
          {{ t('contract.intake.none') }}
        </p>
        <template v-else>
          <p class="mt-2 text-sm font-medium">{{ intake.data.value.service.name }}</p>
          <p
            v-if="intake.data.value.appliedPlan !== null"
            class="mt-1 text-sm text-slate-700 dark:text-slate-200"
            data-test="applied-plan"
          >
            {{ t('contract.intake.appliedPlan', { name: intake.data.value.appliedPlan }) }}
          </p>
          <p
            v-else
            class="mt-1 text-xs text-slate-500 dark:text-slate-400"
            data-test="applied-plan"
          >
            {{ t('contract.intake.noPlan') }}
          </p>
          <p
            v-if="intake.data.value.contracts.length === 0"
            class="mt-2 text-sm text-slate-500 dark:text-slate-400"
          >
            {{ t('contract.intake.noContract') }}
          </p>
          <ul v-else :aria-label="t('contract.intake.contracts')" class="mt-2 space-y-2 text-sm">
            <li v-for="(contract, index) in intake.data.value.contracts" :key="index">
              <p class="flex items-center gap-2 text-xs text-slate-500 dark:text-slate-400">
                {{
                  contract.party.kind === 'COMPANY'
                    ? t('contract.wholeCompany', { name: contract.party.name })
                    : contract.party.name
                }}
                <span
                  v-if="contract.applied"
                  class="rounded-full bg-brand-50 px-2 py-0.5 font-medium text-brand-700 dark:bg-brand-500/15 dark:text-brand-100"
                >
                  {{ t('contract.intake.applied') }}
                </span>
              </p>
              <ContractPeriod :period="contract" />
              <p class="text-xs text-slate-600 dark:text-slate-300">
                {{ t('contract.planOf', { name: contract.plan }) }}
                <template v-if="contract.options.length > 0">
                  ・{{ t('contract.optionsOf', { names: contract.options.join('、') }) }}
                </template>
              </p>
            </li>
          </ul>
        </template>
      </template>
    </QueryState>
  </section>
</template>
