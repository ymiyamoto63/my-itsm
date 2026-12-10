<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import {
  DialogClose,
  DialogContent,
  DialogDescription,
  DialogOverlay,
  DialogPortal,
  DialogRoot,
  DialogTitle,
} from 'reka-ui'
import { cardClass, secondaryButtonClass } from './classes'
import { helpKey, type Shortcut } from './shortcuts'

defineProps<{ shortcuts: Shortcut[] }>()
const open = defineModel<boolean>('open', { required: true })

const { t } = useI18n()
</script>

<template>
  <div>
    <button
      type="button"
      class="text-xs text-muted hover:text-ink-soft hover:underline"
      @click="open = true"
    >
      {{ t('shortcuts.open') }}
    </button>
    <DialogRoot v-model:open="open">
      <DialogPortal>
        <DialogOverlay class="animate-fade fixed inset-0 z-50 bg-scrim/40" />
        <DialogContent
          :class="[
            'animate-pop',
            cardClass,
            'fixed top-[15vh] left-1/2 z-50 w-[calc(100%-2rem)] max-w-sm -translate-x-1/2 p-5',
          ]"
        >
          <DialogTitle class="text-base font-semibold">{{ t('shortcuts.title') }}</DialogTitle>
          <DialogDescription class="mt-1 text-sm text-muted">
            {{ t('shortcuts.description') }}
          </DialogDescription>
          <dl class="mt-4 space-y-2 text-sm">
            <div
              v-for="shortcut in [...shortcuts, { key: helpKey, label: t('shortcuts.help') }]"
              :key="shortcut.key"
              class="flex items-center justify-between gap-4"
            >
              <dt>
                <kbd class="rounded border border-line px-1.5 font-sans text-xs">{{
                  shortcut.key
                }}</kbd>
              </dt>
              <dd class="text-ink-soft">{{ shortcut.label }}</dd>
            </div>
          </dl>
          <div class="mt-5 flex justify-end">
            <DialogClose :class="secondaryButtonClass">{{ t('common.close') }}</DialogClose>
          </div>
        </DialogContent>
      </DialogPortal>
    </DialogRoot>
  </div>
</template>
