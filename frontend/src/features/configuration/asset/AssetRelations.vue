<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { HttpError } from '@/shared/api/http'
import { cardClass, inlineInputClass, inputClass, quietButtonClass } from '@/shared/ui/classes'
import { useDebounced } from '@/shared/ui/debounced'
import QueryState from '@/shared/ui/QueryState.vue'
import {
  assetRelationKinds,
  RELATION_LIMIT,
  useAssetRelations,
  useAssets,
  useRelateAsset,
  useUnrelateAsset,
  type AssetRelationKind,
} from './api'

const props = defineProps<{ assetId: string }>()

const { t } = useI18n()
const relations = useAssetRelations(() => props.assetId)
const relate = useRelateAsset(() => props.assetId)
const unrelate = useUnrelateAsset(() => props.assetId)
const kind = ref<AssetRelationKind>('DEPENDS_ON')
const typed = ref('')
const query = useDebounced(typed)
const found = useAssets(() => ({ query: query.value, typeId: null }))

const uses = computed(() =>
  (relations.data.value ?? []).filter((relation) => relation.from.id === props.assetId),
)
const usedBy = computed(() =>
  (relations.data.value ?? []).filter((relation) => relation.to.id === props.assetId),
)
const related = computed(
  () =>
    new Set((relations.data.value ?? []).flatMap((relation) => [relation.from.id, relation.to.id])),
)
const full = computed(() => (relations.data.value ?? []).length >= RELATION_LIMIT)
const candidates = computed(() =>
  query.value.trim() === ''
    ? []
    : (found.data.value ?? [])
        .filter((asset) => asset.id !== props.assetId && !related.value.has(asset.id))
        .slice(0, 5),
)
const failure = computed(() => {
  const error = relate.error.value ?? unrelate.error.value
  if (error === null) return null
  return error instanceof HttpError && error.status === 409
    ? t('asset.relations.taken')
    : t('asset.relations.failed')
})

watch(
  () => props.assetId,
  () => {
    typed.value = ''
    kind.value = 'DEPENDS_ON'
    relate.reset()
    unrelate.reset()
  },
)

function add(targetId: string) {
  relate.mutate(
    { targetId, kind: kind.value },
    {
      onSuccess: () => {
        typed.value = ''
      },
    },
  )
}
</script>

<template>
  <section :class="[cardClass, 'space-y-4 p-5']" :aria-label="t('asset.relations.title')">
    <div>
      <h2 class="text-sm font-semibold">{{ t('asset.relations.title') }}</h2>
      <p class="mt-1 text-xs text-slate-500 dark:text-slate-400">
        {{ t('asset.relations.lead') }}
      </p>
    </div>
    <QueryState :queries="[relations]">
      <div class="grid gap-4 sm:grid-cols-2">
        <div :aria-label="t('asset.relations.uses')" role="group">
          <h3 class="text-xs font-medium text-slate-500 dark:text-slate-400">
            {{ t('asset.relations.uses') }}
          </h3>
          <ul v-if="uses.length > 0" class="mt-1 space-y-1">
            <li
              v-for="relation in uses"
              :key="relation.id"
              class="flex items-center justify-between gap-2"
            >
              <span class="min-w-0 truncate text-sm">
                <span class="text-xs text-slate-500">
                  {{ t(`asset.relations.kinds.${relation.kind}`) }}
                </span>
                <RouterLink
                  :to="`/assets/${relation.to.id}`"
                  class="ml-1 font-medium hover:underline"
                >
                  {{ relation.to.name }}
                </RouterLink>
                <span class="ml-1 text-xs text-slate-500">{{ relation.to.typeName }}</span>
              </span>
              <button
                type="button"
                :class="quietButtonClass"
                :aria-label="t('asset.relations.remove', { name: relation.to.name })"
                :disabled="unrelate.isPending.value"
                @click="unrelate.mutate(relation.id)"
              >
                ×
              </button>
            </li>
          </ul>
          <p v-else class="mt-1 text-sm text-slate-500 dark:text-slate-400">
            {{ t('asset.relations.noneUses') }}
          </p>
        </div>
        <div :aria-label="t('asset.relations.usedBy')" role="group">
          <h3 class="text-xs font-medium text-slate-500 dark:text-slate-400">
            {{ t('asset.relations.usedBy') }}
          </h3>
          <ul v-if="usedBy.length > 0" class="mt-1 space-y-1">
            <li
              v-for="relation in usedBy"
              :key="relation.id"
              class="flex items-center justify-between gap-2"
            >
              <span class="min-w-0 truncate text-sm">
                <span class="text-xs text-slate-500">
                  {{ t(`asset.relations.inverse.${relation.kind}`) }}
                </span>
                <RouterLink
                  :to="`/assets/${relation.from.id}`"
                  class="ml-1 font-medium hover:underline"
                >
                  {{ relation.from.name }}
                </RouterLink>
                <span class="ml-1 text-xs text-slate-500">{{ relation.from.typeName }}</span>
              </span>
              <button
                type="button"
                :class="quietButtonClass"
                :aria-label="t('asset.relations.remove', { name: relation.from.name })"
                :disabled="unrelate.isPending.value"
                @click="unrelate.mutate(relation.id)"
              >
                ×
              </button>
            </li>
          </ul>
          <p v-else class="mt-1 text-sm text-slate-500 dark:text-slate-400">
            {{ t('asset.relations.noneUsedBy') }}
          </p>
        </div>
      </div>
      <div v-if="!full" class="mt-4 space-y-2">
        <div class="flex flex-wrap gap-2">
          <select v-model="kind" :class="inlineInputClass" :aria-label="t('asset.relations.kind')">
            <option v-for="option in assetRelationKinds" :key="option" :value="option">
              {{ t(`asset.relations.kinds.${option}`) }}
            </option>
          </select>
          <input
            v-model="typed"
            type="search"
            :aria-label="t('asset.relations.find')"
            :placeholder="t('asset.relations.findPlaceholder')"
            :class="[inputClass, 'min-w-0 flex-1']"
          />
        </div>
        <ul v-if="candidates.length > 0" class="space-y-1">
          <li v-for="asset in candidates" :key="asset.id">
            <button
              type="button"
              class="w-full rounded-md px-2 py-1.5 text-left text-sm hover:bg-slate-50 dark:hover:bg-slate-800"
              :disabled="relate.isPending.value"
              @click="add(asset.id)"
            >
              + {{ t('asset.relations.add', { name: asset.name }) }}
              <span class="text-xs text-slate-500">{{ asset.type.name }}</span>
            </button>
          </li>
        </ul>
      </div>
      <p v-if="failure" role="alert" class="mt-2 text-sm text-red-600">{{ failure }}</p>
    </QueryState>
  </section>
</template>
