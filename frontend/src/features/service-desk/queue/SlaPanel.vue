<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { useSla } from './api'
import SlaBadge from './SlaBadge.vue'
import SlaMeter from './SlaMeter.vue'
import { useDurationText } from './duration-text'

const props = defineProps<{ requestKey: string }>()

const { t } = useI18n()
const sla = useSla(() => [props.requestKey])
const durationText = useDurationText()
</script>

<template>
  <div>
    <h2 class="text-xs font-medium text-muted">
      {{ t('queue.sla.title') }}
    </h2>
    <p v-if="sla.isError.value" class="mt-1.5 text-xs text-danger">{{ t('common.loadFailed') }}</p>
    <ul v-else-if="sla.data.value" class="mt-1.5 space-y-2">
      <li v-for="clock in sla.data.value.get(requestKey) ?? []" :key="clock.metric" class="text-sm">
        <div class="flex items-center justify-between gap-2">
          <span>
            {{ clock.metric }}
            <span class="block text-xs text-muted">
              {{ t('queue.sla.goal', { duration: durationText(clock.goalMinutes) }) }}
            </span>
          </span>
          <SlaBadge :clock="clock" />
        </div>
        <SlaMeter :clock="clock" class="mt-1.5" />
      </li>
      <li v-if="(sla.data.value.get(requestKey) ?? []).length === 0" class="text-xs text-muted">
        {{ t('queue.sla.none') }}
      </li>
    </ul>
  </div>
</template>
