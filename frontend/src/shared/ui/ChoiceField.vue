<script setup lang="ts" generic="Value extends string">
import { computed } from 'vue'
import {
  SelectContent,
  SelectItem,
  SelectItemIndicator,
  SelectItemText,
  SelectPortal,
  SelectRoot,
  SelectTrigger,
  SelectViewport,
} from 'reka-ui'
import AppIcon from './AppIcon.vue'
import { cardClass } from './classes'

export interface Choice<V extends string> {
  value: V | null
  label: string
}

const props = defineProps<{
  id?: string
  modelValue: Value | null
  choices: readonly Choice<Value>[]
  disabled?: boolean
  label?: string
  compact?: boolean
}>()

const emit = defineEmits<{ 'update:modelValue': [value: Value | null] }>()

defineSlots<{ choice(props: { choice: Choice<Value> }): unknown }>()

const nothing = 'nothing'

const triggerClass = computed(() =>
  props.compact
    ? 'inline-flex max-w-56 rounded-md border border-line px-2 py-1 text-xs hover:border-line-strong'
    : '-mx-2 flex w-[calc(100%+1rem)] rounded-lg px-2 py-1.5 text-sm hover:bg-sunken',
)

const selected = computed(
  () => props.choices.find((choice) => choice.value === props.modelValue) ?? props.choices[0],
)

function keyOf(value: Value | null): string {
  return value ?? nothing
}

function choose(key: unknown) {
  const choice = props.choices.find((candidate) => keyOf(candidate.value) === key)
  if (choice !== undefined && choice.value !== props.modelValue)
    emit('update:modelValue', choice.value)
}
</script>

<template>
  <SelectRoot :model-value="keyOf(modelValue)" :disabled="disabled" @update:model-value="choose">
    <SelectTrigger
      :id="id"
      :aria-label="label"
      :class="triggerClass"
      class="group items-center gap-2 text-left text-ink transition focus-visible:outline-2 focus-visible:outline-primary disabled:cursor-not-allowed disabled:opacity-60 data-[state=open]:bg-sunken"
    >
      <span class="flex min-w-0 flex-1 items-center gap-2 truncate">
        <slot v-if="selected" name="choice" :choice="selected">{{ selected.label }}</slot>
      </span>
      <span
        :class="compact ? 'opacity-100' : 'opacity-0'"
        class="text-faint transition group-hover:opacity-100 group-focus-visible:opacity-100 group-data-[state=open]:opacity-100 [&>svg]:size-4"
      >
        <AppIcon name="chevron-down" />
      </span>
    </SelectTrigger>
    <SelectPortal>
      <SelectContent
        position="popper"
        :side-offset="4"
        :class="[
          cardClass,
          'z-30 max-h-72 min-w-(--reka-select-trigger-width) overflow-hidden p-1',
        ]"
      >
        <SelectViewport>
          <SelectItem
            v-for="choice in choices"
            :key="keyOf(choice.value)"
            :value="keyOf(choice.value)"
            class="flex cursor-default items-center gap-2 rounded-md px-2 py-1.5 text-sm text-ink outline-none select-none data-highlighted:bg-sunken"
          >
            <SelectItemText as-child>
              <span class="flex min-w-0 flex-1 items-center gap-2 truncate">
                <slot name="choice" :choice="choice">{{ choice.label }}</slot>
              </span>
            </SelectItemText>
            <SelectItemIndicator class="text-primary [&>svg]:size-4">
              <AppIcon name="tick" />
            </SelectItemIndicator>
          </SelectItem>
        </SelectViewport>
      </SelectContent>
    </SelectPortal>
  </SelectRoot>
</template>
