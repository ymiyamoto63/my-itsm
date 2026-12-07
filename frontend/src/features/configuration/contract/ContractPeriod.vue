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
      ACTIVE: 'bg-success-soft text-success-strong',
      ENDED: 'bg-sunken-strong text-ink-soft',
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
