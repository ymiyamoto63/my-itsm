<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { formatDateTime } from '@/features/service-desk/request'
import QueryState from '@/shared/ui/QueryState.vue'
import { useRuleRuns } from './automation-api'

const props = defineProps<{ supportDeskKey: string; ruleId: string }>()

const { t } = useI18n()
const runs = useRuleRuns(
  () => props.supportDeskKey,
  () => props.ruleId,
)
</script>

<template>
  <QueryState :queries="[runs]">
    <p v-if="runs.data.value?.length === 0" class="text-sm text-slate-500 dark:text-slate-400">
      {{ t('supportDeskAdmin.automation.noRuns') }}
    </p>
    <ul v-else class="divide-y divide-slate-100 text-sm dark:divide-slate-800">
      <li
        v-for="(run, position) in runs.data.value"
        :key="position"
        class="flex flex-wrap items-baseline gap-x-3 py-1.5"
      >
        <span
          :class="[
            'rounded-full px-2 py-0.5 text-xs font-medium',
            run.outcome === 'SUCCEEDED'
              ? 'bg-emerald-100 text-emerald-800 dark:bg-emerald-500/20 dark:text-emerald-200'
              : 'bg-red-100 text-red-800 dark:bg-red-500/20 dark:text-red-200',
          ]"
        >
          {{
            t(`supportDeskAdmin.automation.${run.outcome === 'SUCCEEDED' ? 'succeeded' : 'failed'}`)
          }}
        </span>
        <RouterLink
          :to="`/queue/${run.requestKey}`"
          class="font-medium text-brand-600 hover:underline"
        >
          {{ run.requestKey }}
        </RouterLink>
        <time :datetime="run.at" class="text-xs text-slate-500">{{ formatDateTime(run.at) }}</time>
        <span v-if="run.detail !== ''" class="w-full text-xs text-red-700 dark:text-red-300">
          {{ run.detail }}
        </span>
      </li>
    </ul>
  </QueryState>
</template>
