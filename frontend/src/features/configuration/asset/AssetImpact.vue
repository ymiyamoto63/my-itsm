<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { cardClass } from '@/shared/ui/classes'
import QueryState from '@/shared/ui/QueryState.vue'
import { IMPACT_DEPTH, IMPACT_LISTED, useAssetImpact } from './api'

const props = defineProps<{ assetId: string }>()

const { t } = useI18n()
const impact = useAssetImpact(() => props.assetId)
</script>

<template>
  <section :class="[cardClass, 'space-y-3 p-5']" :aria-label="t('asset.impact.title')">
    <div>
      <h2 class="text-sm font-semibold">{{ t('asset.impact.title') }}</h2>
      <p class="mt-1 text-xs text-slate-500 dark:text-slate-400">
        {{ t('asset.impact.lead', { depth: IMPACT_DEPTH }) }}
      </p>
    </div>
    <QueryState :queries="[impact]">
      <template v-if="impact.data.value">
        <div role="group" :aria-label="t('asset.impact.services')">
          <h3 class="text-xs font-medium text-slate-500 dark:text-slate-400">
            {{ t('asset.impact.services') }}
          </h3>
          <ul v-if="impact.data.value.services.length > 0" class="mt-1 flex flex-wrap gap-1.5">
            <li
              v-for="service in impact.data.value.services"
              :key="service.id"
              class="rounded-full bg-amber-100 px-2.5 py-0.5 text-sm text-amber-900 dark:bg-amber-500/15 dark:text-amber-200"
            >
              {{ service.name }}
              <span class="text-xs">{{ t(`serviceCatalog.tiers.${service.tier}`) }}</span>
            </li>
          </ul>
          <p v-else class="mt-1 text-sm text-slate-500 dark:text-slate-400">
            {{ t('asset.impact.noServices') }}
          </p>
        </div>
        <div role="group" :aria-label="t('asset.impact.assets')">
          <h3 class="text-xs font-medium text-slate-500 dark:text-slate-400">
            {{ t('asset.impact.assets') }}
          </h3>
          <ul v-if="impact.data.value.assets.length > 0" class="mt-1 space-y-1">
            <li
              v-for="asset in impact.data.value.assets"
              :key="asset.id"
              class="flex items-center justify-between gap-2 text-sm"
            >
              <RouterLink :to="`/assets/${asset.id}`" class="min-w-0 truncate hover:underline">
                <span class="font-medium">{{ asset.name }}</span>
                <span class="ml-1 text-xs text-slate-500">{{ asset.typeName }}</span>
              </RouterLink>
              <span class="shrink-0 text-xs text-slate-500">
                {{ t('asset.impact.distance', { count: asset.distance }) }}
              </span>
            </li>
          </ul>
          <p v-else class="mt-1 text-sm text-slate-500 dark:text-slate-400">
            {{ t('asset.impact.noAssets') }}
          </p>
          <p v-if="impact.data.value.truncated" class="mt-1 text-xs text-slate-500">
            {{ t('asset.impact.truncated', { count: IMPACT_LISTED }) }}
          </p>
        </div>
      </template>
    </QueryState>
  </section>
</template>
