<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { useCustomSla, useSla } from './api'
import SlaBadge from './SlaBadge.vue'
import { useDurationText } from './duration-text'

const props = defineProps<{ requestKey: string }>()

const { t } = useI18n()
const sla = useSla(() => [props.requestKey])
const custom = useCustomSla(() => props.requestKey)
const durationText = useDurationText()
</script>

<template>
  <div>
    <h2 class="text-xs font-medium text-slate-500 dark:text-slate-400">
      {{ t('queue.sla.title') }}
    </h2>
    <p v-if="sla.isError.value" class="mt-1.5 text-xs text-red-600">{{ t('common.loadFailed') }}</p>
    <ul v-else-if="sla.data.value" class="mt-1.5 space-y-2">
      <li
        v-for="clock in sla.data.value.get(requestKey) ?? []"
        :key="clock.metric"
        class="flex items-center justify-between gap-2 text-sm"
      >
        <span>
          {{ t(`queue.sla.metrics.${clock.metric}`) }}
          <span class="block text-xs text-slate-500 dark:text-slate-400">
            {{ t('queue.sla.goal', { duration: durationText(clock.goalMinutes) }) }}
          </span>
        </span>
        <SlaBadge :clock="clock" />
      </li>
      <li
        v-for="clock in custom.data.value ?? []"
        :key="`custom-${clock.metric}`"
        class="flex items-center justify-between gap-2 text-sm"
      >
        <span>
          {{ clock.metric }}
          <span class="block text-xs text-slate-500 dark:text-slate-400">
            {{ t('queue.sla.goal', { duration: durationText(clock.goalMinutes) }) }}
          </span>
        </span>
        <SlaBadge :clock="clock" />
      </li>
      <li
        v-if="
          (sla.data.value.get(requestKey) ?? []).length + (custom.data.value ?? []).length === 0
        "
        class="text-xs text-slate-500"
      >
        {{ t('queue.sla.none') }}
      </li>
    </ul>
  </div>
</template>
