<script setup lang="ts">
import { ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { inputClass, secondaryButtonClass } from './classes'

const props = defineProps<{ value: string; label: string }>()

const { t } = useI18n()
const copied = ref(false)

watch(
  () => props.value,
  () => {
    copied.value = false
  },
)

async function copy() {
  if (props.value === '') return
  await navigator.clipboard.writeText(props.value)
  copied.value = true
}
</script>

<template>
  <div class="flex gap-2">
    <input
      :value="value"
      readonly
      :aria-label="label"
      :class="[inputClass, 'font-mono text-xs']"
      @focus="($event.target as HTMLInputElement).select()"
    />
    <button type="button" :class="[secondaryButtonClass, 'shrink-0']" @click="copy">
      {{ copied ? t('common.copied') : t('common.copy') }}
    </button>
  </div>
</template>
