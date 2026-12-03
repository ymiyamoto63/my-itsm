<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { cardClass, inputClass, quietButtonClass } from '@/shared/ui/classes'
import { useDebounced } from '@/shared/ui/debounced'
import { useAssets } from './api'

const props = defineProps<{
  section: 'ofRequest' | 'ofService'
  linked: { id: string; name: string; typeName: string }[] | undefined
  pending: boolean
  failed: boolean
  limit?: number
}>()
const emit = defineEmits<{ save: [ids: string[], done: () => void] }>()

const { t } = useI18n()
const typed = ref('')
const query = useDebounced(typed)
const found = useAssets(() => ({ query: query.value, typeId: null }))

const linkedIds = computed(() => new Set((props.linked ?? []).map((asset) => asset.id)))
const full = computed(() => props.limit !== undefined && (props.linked ?? []).length >= props.limit)
const candidates = computed(() =>
  query.value.trim() === ''
    ? []
    : (found.data.value ?? []).filter((asset) => !linkedIds.value.has(asset.id)).slice(0, 5),
)

function save(ids: string[]) {
  emit('save', ids, () => {
    typed.value = ''
  })
}
</script>

<template>
  <section :class="[cardClass, 'space-y-3 p-5']" :aria-label="t(`asset.${section}.title`)">
    <div>
      <h2 class="text-sm font-semibold">{{ t(`asset.${section}.title`) }}</h2>
      <p class="mt-1 text-xs text-slate-500 dark:text-slate-400">
        {{ t(`asset.${section}.lead`) }}
      </p>
    </div>
    <ul v-if="linked && linked.length > 0" class="space-y-1">
      <li v-for="asset in linked" :key="asset.id" class="flex items-center justify-between gap-2">
        <RouterLink :to="`/assets/${asset.id}`" class="min-w-0 truncate text-sm hover:underline">
          <span class="font-medium">{{ asset.name }}</span>
          <span class="ml-1 text-xs text-slate-500">{{ asset.typeName }}</span>
        </RouterLink>
        <button
          type="button"
          :class="quietButtonClass"
          :aria-label="t(`asset.${section}.remove`, { name: asset.name })"
          :disabled="pending"
          @click="save([...linkedIds].filter((id) => id !== asset.id))"
        >
          ×
        </button>
      </li>
    </ul>
    <p v-else-if="linked" class="text-sm text-slate-500 dark:text-slate-400">
      {{ t(`asset.${section}.none`) }}
    </p>
    <p v-if="full" class="text-sm text-slate-500 dark:text-slate-400">
      {{ t(`asset.${section}.full`, { count: limit }) }}
    </p>
    <template v-else>
      <input
        v-model="typed"
        type="search"
        :aria-label="t(`asset.${section}.find`)"
        :placeholder="t(`asset.${section}.findPlaceholder`)"
        :class="inputClass"
      />
      <ul v-if="candidates.length > 0" class="space-y-1">
        <li v-for="asset in candidates" :key="asset.id">
          <button
            type="button"
            class="w-full rounded-md px-2 py-1.5 text-left text-sm hover:bg-slate-50 dark:hover:bg-slate-800"
            :disabled="pending"
            @click="save([...linkedIds, asset.id])"
          >
            + {{ t(`asset.${section}.add`, { name: asset.name }) }}
            <span class="text-xs text-slate-500">
              {{ asset.type.name }}
              <template v-if="asset.owner"> · {{ asset.owner.displayName }}</template>
            </span>
          </button>
        </li>
      </ul>
    </template>
    <p v-if="failed" role="alert" class="text-sm text-red-600">
      {{ t(`asset.${section}.failed`) }}
    </p>
  </section>
</template>
