<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import type { Period } from './api'
import { localToday, stateOn } from './contract-state'

const props = defineProps<{ period: Period }>()

const { t } = useI18n()
const state = computed(() => stateOn(props.period, localToday()))
const badgeClass = computed(
  () =>
    ({
      UPCOMING: 'bg-sky-100 text-sky-900 dark:bg-sky-500/15 dark:text-sky-200',
      ACTIVE: 'bg-emerald-100 text-emerald-900 dark:bg-emerald-500/15 dark:text-emerald-200',
      ENDED: 'bg-slate-200 text-slate-700 dark:bg-slate-700 dark:text-slate-200',
    })[state.value],
)
</script>

<template>
  <span class="inline-flex flex-wrap items-center gap-2">
    <span class="tabular-nums">
      {{
        t('contract.period', {
          startsOn: period.startsOn,
          endsOn: period.endsOn ?? t('contract.noEnd'),
        })
      }}
    </span>
    <span :class="[badgeClass, 'rounded-full px-2 py-0.5 text-xs font-medium']">
      {{ t(`contract.states.${state}`) }}
    </span>
  </span>
</template>
