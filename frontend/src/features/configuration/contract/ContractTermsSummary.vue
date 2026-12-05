<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import type { Contract } from './api'

defineProps<{ contract: Pick<Contract, 'plan' | 'options'>; detailed?: boolean }>()

const { t } = useI18n()
</script>

<template>
  <div class="text-xs text-slate-600 dark:text-slate-300">
    <p>
      {{ t('contract.planOf', { name: contract.plan.name }) }}
      <span v-if="detailed && contract.plan.description" class="text-slate-500 dark:text-slate-400">
        ({{ contract.plan.description }})
      </span>
    </p>
    <ul v-if="contract.options.length > 0" :aria-label="t('contract.options')" class="mt-0.5">
      <li v-for="option in contract.options" :key="option.id">
        {{ t('contract.optionOf', { name: option.name }) }}
        <span v-if="!option.added" class="text-slate-500 dark:text-slate-400">
          {{ t('contract.fromPlan') }}
        </span>
        <span v-if="detailed && option.description" class="text-slate-500 dark:text-slate-400">
          ({{ option.description }})
        </span>
      </li>
    </ul>
  </div>
</template>
