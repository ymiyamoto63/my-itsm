<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { useMyAssets } from './api'

const chosen = defineModel<string[]>({ required: true })
const { t } = useI18n()
const assets = useMyAssets()

function toggle(id: string, on: boolean) {
  chosen.value = on ? [...chosen.value, id] : chosen.value.filter((candidate) => candidate !== id)
}
</script>

<template>
  <fieldset v-if="assets.data.value?.length" class="space-y-2">
    <legend class="text-sm font-medium">{{ t('asset.mine.choose') }}</legend>
    <p class="text-xs text-slate-500 dark:text-slate-400">{{ t('asset.mine.chooseHint') }}</p>
    <div class="max-h-56 space-y-1 overflow-y-auto">
      <label
        v-for="asset in assets.data.value"
        :key="asset.id"
        class="flex items-center gap-2 text-sm"
      >
        <input
          type="checkbox"
          :checked="chosen.includes(asset.id)"
          :disabled="!chosen.includes(asset.id) && chosen.length >= 20"
          @change="toggle(asset.id, ($event.target as HTMLInputElement).checked)"
        />
        <span class="break-words">{{ asset.name }}</span>
        <span class="text-xs text-slate-500 dark:text-slate-400">
          {{ asset.typeName
          }}<template v-if="asset.customer"> · {{ asset.customer.name }}</template>
        </span>
      </label>
    </div>
  </fieldset>
</template>
