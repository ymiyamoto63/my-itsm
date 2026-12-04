<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { PopoverContent, PopoverPortal, PopoverRoot, PopoverTrigger } from 'reka-ui'
import { cardClass } from '@/shared/ui/classes'

const props = defineProps<{
  label: string
  options: { value: string; label: string }[]
  single?: boolean
  emptyHint?: string
}>()
const selected = defineModel<string[]>({ required: true })

const { t } = useI18n()

const summary = computed(() => {
  const labels = props.options
    .filter((option) => selected.value.includes(option.value))
    .map((option) => option.label)
  if (labels.length === 0) return null
  return labels.length <= 2 ? labels.join('、') : t('queue.filter.count', { count: labels.length })
})

function toggle(value: string, checked: boolean) {
  if (props.single) {
    selected.value = checked ? [value] : []
    return
  }
  selected.value = checked
    ? [...selected.value, value]
    : selected.value.filter((candidate) => candidate !== value)
}
</script>

<template>
  <PopoverRoot>
    <PopoverTrigger
      data-test="filter-menu"
      class="inline-flex items-center gap-1.5 rounded-full border px-3 py-1.5 text-sm transition"
      :class="
        summary === null
          ? 'border-slate-300 text-slate-600 hover:bg-slate-50 dark:border-slate-700 dark:text-slate-300 dark:hover:bg-slate-800'
          : 'border-brand-500 bg-brand-50 text-brand-700 dark:bg-brand-500/15 dark:text-brand-100'
      "
    >
      <span
        ><span class="font-medium">{{ label }}</span
        ><template v-if="summary !== null">: {{ summary }}</template></span
      >
      <span aria-hidden="true" class="text-xs">▾</span>
    </PopoverTrigger>
    <PopoverPortal>
      <PopoverContent
        :side-offset="6"
        align="start"
        :class="[cardClass, 'z-30 max-h-80 w-64 overflow-y-auto p-2 text-sm']"
      >
        <p v-if="options.length === 0" class="px-2 py-1.5 text-slate-500 dark:text-slate-400">
          {{ emptyHint }}
        </p>
        <label
          v-for="option in options"
          :key="option.value"
          class="flex cursor-pointer items-center gap-2 rounded-md px-2 py-1.5 hover:bg-slate-50 dark:hover:bg-slate-800"
        >
          <input
            type="checkbox"
            class="size-4"
            :checked="selected.includes(option.value)"
            @change="toggle(option.value, ($event.target as HTMLInputElement).checked)"
          />
          {{ option.label }}
        </label>
      </PopoverContent>
    </PopoverPortal>
  </PopoverRoot>
</template>
