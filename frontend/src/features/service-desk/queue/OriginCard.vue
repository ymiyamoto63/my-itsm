<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { MigratedBadge, type ServiceRequest } from '@/features/service-desk/request'
import { cardClass } from '@/shared/ui/classes'

defineProps<{ origin: NonNullable<ServiceRequest['origin']> }>()

const { t } = useI18n()
</script>

<template>
  <section :class="[cardClass, 'space-y-3 p-4']" :aria-label="t('queue.origin.title')">
    <h2 class="flex items-center gap-2 text-sm font-semibold">
      {{ t('queue.origin.title') }}
      <MigratedBadge />
    </h2>
    <p class="text-xs text-secondary">{{ t('queue.origin.lead') }}</p>
    <dl class="space-y-2 text-sm">
      <div>
        <dt class="text-xs text-muted">{{ t('queue.origin.key') }}</dt>
        <dd>{{ origin.key }}</dd>
      </div>
      <div v-if="origin.reporter">
        <dt class="text-xs text-muted">{{ t('queue.origin.reporter') }}</dt>
        <dd>{{ origin.reporter }}</dd>
      </div>
      <div v-if="origin.customer">
        <dt class="text-xs text-muted">{{ t('queue.origin.customer') }}</dt>
        <dd>{{ origin.customer }}</dd>
      </div>
      <div v-if="origin.assignee">
        <dt class="text-xs text-muted">{{ t('queue.origin.assignee') }}</dt>
        <dd>{{ origin.assignee }}</dd>
      </div>
    </dl>
  </section>
</template>
