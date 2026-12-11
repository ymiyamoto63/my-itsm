<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { shortTime, useAffectedMaintenanceWindows, type MaintenanceWindow } from './api'

const props = defineProps<{ requestKey: string; plan: { start: string; end: string } | null }>()

const { t } = useI18n()
const affected = useAffectedMaintenanceWindows(
  () => props.requestKey,
  () => props.plan,
)

function text(window: MaintenanceWindow): string {
  return `${t(`maintenanceWindow.days.${window.day}`)} ${shortTime(window.start)}〜${shortTime(window.end)}`
}
</script>

<template>
  <div
    v-if="(affected.data.value ?? []).length > 0"
    class="space-y-2"
    role="group"
    :aria-label="t('maintenanceWindow.change.title')"
  >
    <p class="text-xs font-medium">{{ t('maintenanceWindow.change.title') }}</p>
    <ul class="space-y-1">
      <li v-for="company in affected.data.value" :key="company.id" class="text-xs">
        <span class="font-medium">{{ company.name }}</span>
        <span class="text-muted"> {{ company.windows.map(text).join('、') }}</span>
        <span v-if="company.fits === false" class="ml-1 font-medium text-danger">
          ⚠ {{ t('maintenanceWindow.change.outside') }}
        </span>
        <span v-else-if="company.fits === true" class="ml-1 text-success">
          {{ t('maintenanceWindow.change.inside') }}
        </span>
        <span v-else class="ml-1 text-muted">{{ t('maintenanceWindow.change.unplanned') }}</span>
      </li>
    </ul>
  </div>
</template>
