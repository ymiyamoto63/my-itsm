<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRouter } from 'vue-router'
import { useCurrentUser } from '@/features/platform/auth'
import { cardClass, emptyStateClass, inputClass, primaryButtonClass } from '@/shared/ui/classes'
import { useDebounced } from '@/shared/ui/debounced'
import QueryState from '@/shared/ui/QueryState.vue'
import { useAsset, useAssets, useAssetTypes } from './api'
import AssetEditor from './AssetEditor.vue'
import AssetImpact from './AssetImpact.vue'
import AssetRelations from './AssetRelations.vue'
import AssetRequests from './AssetRequests.vue'
import AssetServices from './AssetServices.vue'
import AssetTypesPanel from './AssetTypesPanel.vue'

const props = defineProps<{ assetId?: string }>()

const { t } = useI18n()
const router = useRouter()
const user = useCurrentUser()
const types = useAssetTypes()
const typed = ref('')
const query = useDebounced(typed)
const typeId = ref<string | null>(null)
const assets = useAssets(() => ({ query: query.value, typeId: typeId.value }))
const selected = useAsset(() => props.assetId)
const creating = ref(false)

const current = computed(() => (props.assetId === undefined ? null : (selected.data.value ?? null)))

function open(id: string) {
  creating.value = false
  void router.push({ name: 'asset', params: { assetId: id } })
}

function startCreating() {
  creating.value = true
  void router.push({ name: 'assets' })
}
</script>

<template>
  <section class="mx-auto max-w-7xl px-6 py-8">
    <div class="flex flex-wrap items-end justify-between gap-4">
      <div>
        <h1 class="text-xl font-semibold">{{ t('asset.title') }}</h1>
        <p class="mt-1 text-sm text-slate-500 dark:text-slate-400">{{ t('asset.lead') }}</p>
      </div>
      <button
        type="button"
        :class="primaryButtonClass"
        :disabled="(types.data.value ?? []).length === 0"
        @click="startCreating"
      >
        + {{ t('asset.add') }}
      </button>
    </div>

    <QueryState :queries="[types]">
      <p v-if="types.data.value?.length === 0" :class="[emptyStateClass, 'mt-6']">
        {{ user.data.value?.role === 'ADMIN' ? t('asset.noTypesAdmin') : t('asset.noTypes') }}
      </p>
      <div class="mt-6 grid items-start gap-6 lg:grid-cols-[22rem_minmax(0,1fr)]">
        <div :class="[cardClass, 'space-y-3 p-4']">
          <input
            v-model="typed"
            type="search"
            :aria-label="t('asset.search')"
            :placeholder="t('asset.searchPlaceholder')"
            :class="inputClass"
          />
          <select v-model="typeId" :aria-label="t('asset.type')" :class="inputClass">
            <option :value="null">{{ t('asset.allTypes') }}</option>
            <option v-for="type in types.data.value" :key="type.id" :value="type.id">
              {{ type.name }}
            </option>
          </select>
          <QueryState :queries="[assets]">
            <p
              v-if="assets.data.value?.length === 0"
              class="py-6 text-center text-sm text-slate-500"
            >
              {{ t('asset.empty') }}
            </p>
            <nav v-else :aria-label="t('asset.list')">
              <ul class="divide-y divide-slate-100 dark:divide-slate-800">
                <li v-for="asset in assets.data.value" :key="asset.id">
                  <button
                    type="button"
                    class="w-full rounded-md px-2 py-2 text-left transition hover:bg-slate-50 dark:hover:bg-slate-800"
                    :class="{ 'bg-slate-100 dark:bg-slate-800': asset.id === assetId }"
                    @click="open(asset.id)"
                  >
                    <span class="block text-sm font-medium">{{ asset.name }}</span>
                    <span class="block text-xs text-slate-500">
                      {{ asset.type.name }}
                      <template v-if="asset.customer"> · {{ asset.customer.name }}</template>
                      <template v-if="asset.owner"> · {{ asset.owner.displayName }}</template>
                    </span>
                  </button>
                </li>
              </ul>
            </nav>
          </QueryState>
        </div>

        <div class="space-y-6">
          <AssetEditor
            v-if="creating && assetId === undefined && types.data.value"
            :asset="null"
            :types="types.data.value"
            @saved="(asset) => open(asset.id)"
          />
          <template v-else-if="assetId !== undefined">
            <QueryState :queries="[selected]" :not-found="t('asset.notFound')">
              <template v-if="current && types.data.value">
                <AssetEditor
                  :asset="current"
                  :types="types.data.value"
                  @deleted="router.push({ name: 'assets' })"
                />
                <AssetRelations :asset-id="current.id" class="mt-6" />
                <AssetServices :asset-id="current.id" class="mt-6" />
                <AssetImpact :asset-id="current.id" class="mt-6" />
                <AssetRequests :asset-id="current.id" class="mt-6" />
              </template>
            </QueryState>
          </template>
          <p v-else :class="emptyStateClass">{{ t('asset.pick') }}</p>
          <AssetTypesPanel
            v-if="user.data.value?.role === 'ADMIN' && types.data.value"
            :types="types.data.value"
          />
        </div>
      </div>
    </QueryState>
  </section>
</template>
