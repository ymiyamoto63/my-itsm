<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { cardClass } from '@/shared/ui/classes'
import EmptyState from '@/shared/ui/EmptyState.vue'
import QueryState from '@/shared/ui/QueryState.vue'
import { useMyAssets, type MyAsset } from './api'

const { t } = useI18n()
const assets = useMyAssets()

const groups = computed(() => {
  const byHolder = new Map<string, { label: string; assets: MyAsset[] }>()
  for (const asset of assets.data.value ?? []) {
    const key = asset.customer === null ? 'mine' : asset.customer.id
    const label =
      asset.customer === null
        ? t('asset.mine.usedByMe')
        : asset.customer.kind === 'COMPANY'
          ? t('asset.wholeCompany', { name: asset.customer.name })
          : asset.customer.name
    const group = byHolder.get(key) ?? { label, assets: [] }
    group.assets.push(asset)
    byHolder.set(key, group)
  }
  return [...byHolder.values()]
})
import AppPage from '@/shared/ui/AppPage.vue'
</script>

<template>
  <AppPage :title="t('asset.mine.title')" :lead="t('asset.mine.lead')"
    ><QueryState :queries="[assets]">
      <EmptyState
        v-if="assets.data.value?.length === 0"
        class="mt-6"
        :message="t('asset.mine.empty')"
      />
      <section
        v-for="group in groups"
        :key="group.label"
        :aria-label="group.label"
        class="mt-6 space-y-2"
      >
        <h2 class="text-sm font-semibold text-slate-600 dark:text-slate-300">{{ group.label }}</h2>
        <ul :class="[cardClass, 'divide-y divide-slate-100 dark:divide-slate-800']">
          <li v-for="asset in group.assets" :key="asset.id" class="space-y-1 px-5 py-4">
            <p class="font-medium break-words">
              {{ asset.name }}
              <span class="ml-2 text-xs font-normal text-slate-500 dark:text-slate-400">
                {{ asset.typeName }}
              </span>
            </p>
            <p v-if="asset.userName" class="text-xs text-slate-500 dark:text-slate-400">
              {{ t('asset.mine.user', { name: asset.userName }) }}
            </p>
            <dl
              v-if="asset.attributes.length > 0"
              class="flex flex-wrap gap-x-4 gap-y-1 text-xs text-slate-600 dark:text-slate-300"
            >
              <div v-for="attribute in asset.attributes" :key="attribute.name" class="flex gap-1">
                <dt class="text-slate-500 dark:text-slate-400">{{ attribute.name }}</dt>
                <dd>{{ attribute.value }}</dd>
              </div>
            </dl>
          </li>
        </ul>
      </section>
    </QueryState>
  </AppPage>
</template>
