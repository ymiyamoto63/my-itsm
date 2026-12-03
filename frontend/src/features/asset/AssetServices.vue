<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { cardClass } from '@/shared/ui/classes'
import QueryState from '@/shared/ui/QueryState.vue'
import { useAssetServices } from './api'

const props = defineProps<{ assetId: string }>()

const { t } = useI18n()
const services = useAssetServices(() => props.assetId)
</script>

<template>
  <section :class="[cardClass, 'space-y-3 p-5']" :aria-label="t('asset.services.title')">
    <h2 class="text-sm font-semibold">{{ t('asset.services.title') }}</h2>
    <QueryState :queries="[services]">
      <p
        v-if="services.data.value?.length === 0"
        class="text-sm text-slate-500 dark:text-slate-400"
      >
        {{ t('asset.services.empty') }}
      </p>
      <ul v-else class="space-y-1">
        <li
          v-for="service in services.data.value"
          :key="service.id"
          class="flex items-center justify-between gap-2 text-sm"
        >
          <RouterLink to="/services" class="min-w-0 truncate font-medium hover:underline">
            {{ service.name }}
          </RouterLink>
          <span class="shrink-0 text-xs text-slate-500">
            {{ t(`serviceCatalog.tiers.${service.tier}`) }}
          </span>
        </li>
      </ul>
    </QueryState>
  </section>
</template>
