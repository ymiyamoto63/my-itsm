<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { useServiceStatus } from './api'
import { conditionClass } from './tone-classes'

const { t } = useI18n()
const status = useServiceStatus()
const troubled = computed(() =>
  (status.data.value?.services ?? []).filter((service) => service.condition !== 'OPERATIONAL'),
)
</script>

<template>
  <section
    v-if="troubled.length > 0"
    :aria-label="t('announcement.status.title')"
    class="rounded-xl border border-warning-line bg-warning-soft px-4 py-3 text-warning-strong"
  >
    <p class="text-sm font-semibold">
      {{ t('announcement.status.summary', { count: troubled.length }) }}
    </p>
    <ul class="mt-2 flex flex-wrap gap-2 text-sm">
      <li v-for="service in troubled" :key="service.itServiceKey" class="flex items-center gap-1">
        <span
          :class="[
            'rounded-full px-2 py-0.5 text-xs font-semibold',
            conditionClass[service.condition],
          ]"
        >
          {{ t(`announcement.status.conditions.${service.condition}`) }}
        </span>
        {{ service.itServiceName }}
      </li>
    </ul>
    <RouterLink
      :to="{ name: 'service-status' }"
      class="mt-2 inline-block text-sm font-medium underline"
    >
      {{ t('announcement.status.seeAll') }}
    </RouterLink>
  </section>
</template>
