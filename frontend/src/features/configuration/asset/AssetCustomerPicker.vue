<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import type { CustomerScope } from '@/features/platform/it-service'
import { inputClass, secondaryButtonClass } from '@/shared/ui/classes'
import { useAssets } from './api'

const emit = defineEmits<{ pick: [customer: Pick<CustomerScope, 'kind' | 'id'>] }>()

const { t } = useI18n()
const query = ref('')
const assets = useAssets(() => ({ query: query.value.trim(), typeId: null }))
const held = computed(() =>
  query.value.trim() === ''
    ? []
    : (assets.data.value ?? []).filter((asset) => asset.customer !== null).slice(0, 10),
)
</script>

<template>
  <div class="space-y-2">
    <label for="asset-customer-query" class="block text-xs font-medium">
      {{ t('asset.customerPicker.label') }}
    </label>
    <input
      id="asset-customer-query"
      v-model="query"
      type="search"
      :placeholder="t('asset.customerPicker.placeholder')"
      :class="inputClass"
    />
    <ul v-if="held.length > 0" class="space-y-1">
      <li
        v-for="asset in held"
        :key="asset.id"
        class="flex flex-wrap items-center justify-between gap-2 text-sm"
      >
        <span>
          {{ asset.name }}
          <span class="text-xs text-slate-500 dark:text-slate-400">
            {{ asset.customer?.name }}
          </span>
        </span>
        <button
          type="button"
          :class="secondaryButtonClass"
          :aria-label="t('asset.customerPicker.addLabel', { name: asset.name })"
          @click="asset.customer && emit('pick', asset.customer)"
        >
          {{ t('asset.customerPicker.add') }}
        </button>
      </li>
    </ul>
    <p
      v-else-if="query.trim() !== '' && assets.data.value"
      class="text-xs text-slate-500 dark:text-slate-400"
    >
      {{ t('asset.customerPicker.none') }}
    </p>
  </div>
</template>
