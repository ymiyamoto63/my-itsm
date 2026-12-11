<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRouter } from 'vue-router'
import { useCurrentUser } from '@/features/platform/auth'
import {
  cardClass,
  inputClass,
  primaryButtonClass,
  secondaryButtonClass,
} from '@/shared/ui/classes'
import { useDebounced } from '@/shared/ui/debounced'
import EmptyState from '@/shared/ui/EmptyState.vue'
import QueryState from '@/shared/ui/QueryState.vue'
import { useAsset, useAssets, useAssetTypes } from './api'
import { groupByHolder } from './asset-groups'
import AssetEditor from './AssetEditor.vue'
import AssetImpact from './AssetImpact.vue'
import AssetImportPanel from './AssetImportPanel.vue'
import AssetRelations from './AssetRelations.vue'
import AssetRequests from './AssetRequests.vue'
import AssetServices from './AssetServices.vue'
import AssetTypesPanel from './AssetTypesPanel.vue'
import AppPage from '@/shared/ui/AppPage.vue'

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
const importing = ref(false)

const groups = computed(() =>
  groupByHolder(assets.data.value ?? [], {
    none: t('asset.ownCompany'),
    wholeCompany: (name) => t('asset.wholeCompany', { name }),
  }),
)

const current = computed(() => (props.assetId === undefined ? null : (selected.data.value ?? null)))

function open(id: string) {
  creating.value = false
  importing.value = false
  void router.push({ name: 'asset', params: { assetId: id } })
}

function startCreating() {
  creating.value = true
  importing.value = false
  void router.push({ name: 'assets' })
}

function startImporting() {
  importing.value = true
  creating.value = false
  void router.push({ name: 'assets' })
}
</script>

<template>
  <AppPage width="wide" :title="t('asset.title')" :lead="t('asset.lead')">
    <template #actions>
      <button
        type="button"
        :class="secondaryButtonClass"
        :disabled="(types.data.value ?? []).length === 0"
        @click="startImporting"
      >
        {{ t('asset.importCsv') }}
      </button>
      <button
        type="button"
        :class="primaryButtonClass"
        :disabled="(types.data.value ?? []).length === 0"
        @click="startCreating"
      >
        {{ t('asset.add') }}
      </button>
    </template>

    <QueryState :queries="[types]">
      <EmptyState
        v-if="types.data.value?.length === 0"
        class="mt-6"
        :message="user.data.value?.role === 'ADMIN' ? t('asset.noTypesAdmin') : t('asset.noTypes')"
      />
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
            <p v-if="assets.data.value?.length === 0" class="py-6 text-center text-sm text-muted">
              {{ t('asset.empty') }}
            </p>
            <nav v-else :aria-label="t('asset.list')" class="space-y-3">
              <section
                v-for="group in groups"
                :key="group.key"
                :aria-label="group.label"
                data-test="asset-group"
              >
                <h2 class="px-2 pb-1 text-xs font-semibold text-muted">
                  {{ group.label }}
                  <span class="font-normal">({{ group.assets.length }})</span>
                </h2>
                <ul class="divide-y divide-line">
                  <li v-for="asset in group.assets" :key="asset.id">
                    <button
                      type="button"
                      class="w-full rounded-md px-2 py-2 text-left transition hover:bg-sunken"
                      :class="{ 'bg-sunken ': asset.id === assetId }"
                      @click="open(asset.id)"
                    >
                      <span class="block text-sm font-medium">{{ asset.name }}</span>
                      <span class="block text-xs text-secondary">
                        {{ asset.type.name }}
                        <template v-if="asset.owner"> · {{ asset.owner.displayName }}</template>
                      </span>
                    </button>
                  </li>
                </ul>
              </section>
            </nav>
          </QueryState>
        </div>

        <div class="space-y-6">
          <AssetImportPanel v-if="importing && assetId === undefined" @close="importing = false" />
          <AssetEditor
            v-else-if="creating && assetId === undefined && types.data.value"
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
          <EmptyState v-else class="mt-6" :message="t('asset.pick')" />
          <AssetTypesPanel
            v-if="user.data.value?.role === 'ADMIN' && types.data.value"
            :types="types.data.value"
          />
        </div>
      </div>
    </QueryState>
  </AppPage>
</template>
