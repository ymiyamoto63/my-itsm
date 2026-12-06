<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useStaff } from './api'
import { mentionCandidates, mentionQuery, type Mentionable } from './mentions'

const props = defineProps<{ textBeforeCaret: string; listId: string }>()
const emit = defineEmits<{ pick: [person: Mentionable] }>()

const { t } = useI18n()
const staff = useStaff()
const query = computed(() => mentionQuery(props.textBeforeCaret))
const dismissed = ref(false)
const candidates = computed(() =>
  query.value === null ? [] : mentionCandidates(staff.data.value ?? [], query.value),
)
const active = ref(0)
const open = computed(() => !dismissed.value && candidates.value.length > 0)

watch(query, () => {
  active.value = 0
  dismissed.value = false
})

function move(step: number) {
  const count = candidates.value.length
  active.value = (active.value + step + count) % count
}

function choose() {
  const person = candidates.value[active.value]
  if (person !== undefined) emit('pick', person)
}

function dismiss() {
  dismissed.value = true
}

defineExpose({ open, move, choose, dismiss })
</script>

<template>
  <ul
    v-if="open"
    :id="listId"
    role="listbox"
    :aria-label="t('request.composer.mention')"
    class="mx-4 mb-3 max-w-sm divide-y divide-slate-200 overflow-hidden rounded-lg border border-slate-200 bg-white text-sm shadow-sm dark:divide-slate-800 dark:border-slate-700 dark:bg-slate-900"
  >
    <li
      v-for="(person, position) in candidates"
      :key="person.id"
      role="option"
      tabindex="-1"
      :aria-selected="position === active"
      :class="[
        'cursor-pointer px-3 py-1.5',
        position === active
          ? 'bg-brand-50 text-brand-800 dark:bg-brand-500/15 dark:text-brand-100'
          : '',
      ]"
      @mousedown.prevent="emit('pick', person)"
    >
      @{{ person.displayName }}
    </li>
  </ul>
</template>
