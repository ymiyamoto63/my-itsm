<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { cardClass } from '@/shared/ui/classes'
import EmptyState from '@/shared/ui/EmptyState.vue'
import QueryState from '@/shared/ui/QueryState.vue'
import { useMyAssets } from './api'
import { groupByHolder } from './asset-groups'
import AppPage from '@/shared/ui/AppPage.vue'

const { t } = useI18n()
const assets = useMyAssets()

const groups = computed(() =>
  groupByHolder(assets.data.value ?? [], {
    none: t('asset.mine.usedByMe'),
    wholeCompany: (name) => t('asset.wholeCompany', { name }),
  }),
)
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
        :key="group.key"
        :aria-label="group.label"
        class="mt-6 space-y-2"
      >
        <h2 class="text-sm font-semibold text-secondary">{{ group.label }}</h2>
        <ul :class="[cardClass, 'divide-y divide-line ']">
          <li v-for="asset in group.assets" :key="asset.id" class="space-y-1 px-5 py-4">
            <p class="font-medium break-words">
              {{ asset.name }}
              <span class="ml-2 text-xs font-normal text-muted">
                {{ asset.typeName }}
              </span>
            </p>
            <p v-if="asset.userName" class="text-xs text-muted">
              {{ t('asset.mine.user', { name: asset.userName }) }}
            </p>
            <dl
              v-if="asset.attributes.length > 0"
              class="flex flex-wrap gap-x-4 gap-y-1 text-xs text-secondary"
            >
              <div v-for="attribute in asset.attributes" :key="attribute.name" class="flex gap-1">
                <dt class="text-muted">{{ attribute.name }}</dt>
                <dd>{{ attribute.value }}</dd>
              </div>
            </dl>
          </li>
        </ul>
      </section>
    </QueryState>
  </AppPage>
</template>
