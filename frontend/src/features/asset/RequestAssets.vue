<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { cardClass, inputClass, quietButtonClass } from '@/shared/ui/classes'
import { useDebounced } from '@/shared/ui/debounced'
import { useAssets, useLinkAssets, useRequestAssets } from './api'

const props = defineProps<{ requestKey: string }>()

const { t } = useI18n()
const linked = useRequestAssets(() => props.requestKey)
const link = useLinkAssets(() => props.requestKey)
const typed = ref('')
const query = useDebounced(typed)
const found = useAssets(() => ({ query: query.value, typeId: null }))

const linkedIds = computed(() => new Set((linked.data.value ?? []).map((asset) => asset.id)))
const candidates = computed(() =>
  query.value.trim() === ''
    ? []
    : (found.data.value ?? []).filter((asset) => !linkedIds.value.has(asset.id)).slice(0, 5),
)

function save(ids: string[]) {
  link.mutate(ids, {
    onSuccess: () => {
      typed.value = ''
    },
  })
}
</script>

<template>
  <section :class="[cardClass, 'space-y-3 p-5']" :aria-label="t('asset.ofRequest.title')">
    <div>
      <h2 class="text-sm font-semibold">{{ t('asset.ofRequest.title') }}</h2>
      <p class="mt-1 text-xs text-slate-500 dark:text-slate-400">
        {{ t('asset.ofRequest.lead') }}
      </p>
    </div>
    <ul v-if="linked.data.value && linked.data.value.length > 0" class="space-y-1">
      <li
        v-for="asset in linked.data.value"
        :key="asset.id"
        class="flex items-center justify-between gap-2"
      >
        <RouterLink :to="`/assets/${asset.id}`" class="min-w-0 truncate text-sm hover:underline">
          <span class="font-medium">{{ asset.name }}</span>
          <span class="ml-1 text-xs text-slate-500">{{ asset.typeName }}</span>
        </RouterLink>
        <button
          type="button"
          :class="quietButtonClass"
          :aria-label="t('asset.ofRequest.remove', { name: asset.name })"
          :disabled="link.isPending.value"
          @click="save([...linkedIds].filter((id) => id !== asset.id))"
        >
          ×
        </button>
      </li>
    </ul>
    <p v-else-if="linked.data.value" class="text-sm text-slate-500 dark:text-slate-400">
      {{ t('asset.ofRequest.none') }}
    </p>
    <input
      v-model="typed"
      type="search"
      :aria-label="t('asset.ofRequest.find')"
      :placeholder="t('asset.ofRequest.findPlaceholder')"
      :class="inputClass"
    />
    <ul v-if="candidates.length > 0" class="space-y-1">
      <li v-for="asset in candidates" :key="asset.id">
        <button
          type="button"
          class="w-full rounded-md px-2 py-1.5 text-left text-sm hover:bg-slate-50 dark:hover:bg-slate-800"
          :disabled="link.isPending.value"
          @click="save([...linkedIds, asset.id])"
        >
          + {{ t('asset.ofRequest.add', { name: asset.name }) }}
          <span class="text-xs text-slate-500">
            {{ asset.type.name }}
            <template v-if="asset.owner"> · {{ asset.owner.displayName }}</template>
          </span>
        </button>
      </li>
    </ul>
    <p v-if="link.error.value" role="alert" class="text-sm text-red-600">
      {{ t('asset.ofRequest.failed') }}
    </p>
  </section>
</template>
