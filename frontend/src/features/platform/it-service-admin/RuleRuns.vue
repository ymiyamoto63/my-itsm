<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { formatDateTime } from '@/features/service-desk/request'
import QueryState from '@/shared/ui/QueryState.vue'
import { useRuleRuns } from './automation-api'

const props = defineProps<{ itServiceKey: string; ruleId: string }>()

const { t } = useI18n()
const runs = useRuleRuns(
  () => props.itServiceKey,
  () => props.ruleId,
)
</script>

<template>
  <QueryState :queries="[runs]">
    <p v-if="runs.data.value?.length === 0" class="text-sm text-muted">
      {{ t('itServiceAdmin.automation.noRuns') }}
    </p>
    <ul v-else class="divide-y divide-line text-sm">
      <li
        v-for="(run, position) in runs.data.value"
        :key="position"
        class="flex flex-wrap items-baseline gap-x-3 py-1.5"
      >
        <span
          :class="[
            'rounded-full px-2 py-0.5 text-xs font-medium',
            run.outcome === 'SUCCEEDED'
              ? 'bg-success-soft text-success-strong'
              : 'bg-danger-soft text-danger-strong',
          ]"
        >
          {{
            t(`itServiceAdmin.automation.${run.outcome === 'SUCCEEDED' ? 'succeeded' : 'failed'}`)
          }}
        </span>
        <RouterLink
          :to="`/queue/${run.requestKey}`"
          class="font-medium text-brand-600 hover:underline"
        >
          {{ run.requestKey }}
        </RouterLink>
        <time :datetime="run.at" class="text-xs text-muted">{{ formatDateTime(run.at) }}</time>
        <span v-if="run.detail !== ''" class="w-full text-xs text-danger">
          {{ run.detail }}
        </span>
      </li>
    </ul>
  </QueryState>
</template>
