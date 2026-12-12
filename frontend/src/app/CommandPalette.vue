<script setup lang="ts">
import { computed, onBeforeUnmount, onMounted, ref, useId, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRouter } from 'vue-router'
import {
  DialogContent,
  DialogDescription,
  DialogOverlay,
  DialogPortal,
  DialogRoot,
  DialogTitle,
} from 'reka-ui'
import AppIcon from '@/shared/ui/AppIcon.vue'
import { cardClass } from '@/shared/ui/classes'
import { commandsFor } from './command-palette'
import type { NavGroup } from './navigation'

const { groups, staff } = defineProps<{ groups: NavGroup[]; staff: boolean }>()

const { t } = useI18n()
const router = useRouter()
const open = ref(false)
const query = ref('')
const active = ref(0)
const listId = useId()

const commands = computed(() =>
  commandsFor(query.value, groups, staff, {
    openRequest: (key) => t('nav.palette.openRequest', { key }),
    searchQueue: (text) => t('nav.palette.searchQueue', { text }),
  }),
)

watch(query, () => {
  active.value = 0
})
watch(open, (isOpen) => {
  if (isOpen) query.value = ''
})

function isTyping(target: EventTarget | null): boolean {
  return (
    target instanceof HTMLElement &&
    (target.isContentEditable || ['INPUT', 'TEXTAREA', 'SELECT'].includes(target.tagName))
  )
}

function toggleOnShortcut(event: KeyboardEvent) {
  const slash =
    event.key === '/' &&
    !event.ctrlKey &&
    !event.metaKey &&
    !event.altKey &&
    !open.value &&
    !isTyping(event.target)
  const controlK =
    event.key.toLowerCase() === 'k' && (event.ctrlKey || event.metaKey) && !event.altKey
  if (!slash && !controlK) return
  event.preventDefault()
  open.value = controlK ? !open.value : true
}

onMounted(() => {
  window.addEventListener('keydown', toggleOnShortcut)
})
onBeforeUnmount(() => {
  window.removeEventListener('keydown', toggleOnShortcut)
})

function move(step: number) {
  const count = commands.value.length
  if (count === 0) return
  active.value = (active.value + step + count) % count
}

async function go(index = active.value) {
  const command = commands.value[index]
  if (command === undefined) return
  open.value = false
  await router.push(command.to)
}

function keydown(event: KeyboardEvent) {
  if (event.isComposing) return
  const steps: Record<string, () => void> = {
    ArrowDown: () => {
      move(1)
    },
    ArrowUp: () => {
      move(-1)
    },
    Enter: () => {
      void go()
    },
  }
  const step = steps[event.key]
  if (step === undefined) return
  event.preventDefault()
  step()
}

defineExpose({
  show: () => {
    open.value = true
  },
})
</script>

<template>
  <DialogRoot v-model:open="open">
    <DialogPortal>
      <DialogOverlay class="animate-fade fixed inset-0 z-50 bg-scrim/40" />
      <DialogContent
        :class="[
          'animate-pop',
          cardClass,
          'fixed top-[15vh] left-1/2 z-50 flex max-h-[70vh] w-[calc(100%-2rem)] max-w-lg -translate-x-1/2 flex-col overflow-hidden',
        ]"
      >
        <DialogTitle class="sr-only">{{ t('nav.palette.title') }}</DialogTitle>
        <DialogDescription class="sr-only">{{ t('nav.palette.description') }}</DialogDescription>
        <div class="flex items-center gap-2 border-b border-line px-4">
          <AppIcon name="search" class="text-faint" />
          <input
            v-model="query"
            role="combobox"
            :aria-label="t('nav.palette.title')"
            :aria-expanded="commands.length > 0"
            :aria-controls="listId"
            :aria-activedescendant="commands.length > 0 ? `${listId}-${active}` : undefined"
            :placeholder="t('nav.palette.placeholder')"
            class="w-full bg-transparent py-3 text-sm outline-none placeholder:text-muted"
            @keydown="keydown"
          />
        </div>
        <ul
          v-if="commands.length > 0"
          :id="listId"
          role="listbox"
          :aria-label="t('nav.palette.results')"
          class="min-h-0 flex-1 overflow-y-auto p-2"
        >
          <li
            v-for="(command, index) in commands"
            :id="`${listId}-${index}`"
            :key="command.id"
            role="option"
            tabindex="-1"
            :aria-selected="index === active"
            class="flex cursor-pointer items-center justify-between gap-3 rounded-lg px-3 py-2 text-sm"
            :class="index === active ? 'bg-primary-soft text-primary-strong' : 'text-ink-soft'"
            @mousemove="active = index"
            @click="go(index)"
            @keydown.enter="go(index)"
          >
            <span class="min-w-0 truncate">{{ command.label }}</span>
            <span v-if="command.hint" class="shrink-0 text-xs text-muted">{{ command.hint }}</span>
          </li>
        </ul>
        <p v-else class="px-4 py-6 text-center text-sm text-muted">
          {{ t('nav.palette.none') }}
        </p>
      </DialogContent>
    </DialogPortal>
  </DialogRoot>
</template>
