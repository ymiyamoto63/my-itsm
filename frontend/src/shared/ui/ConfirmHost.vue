<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import {
  AlertDialogCancel,
  AlertDialogContent,
  AlertDialogDescription,
  AlertDialogOverlay,
  AlertDialogPortal,
  AlertDialogRoot,
  AlertDialogTitle,
} from 'reka-ui'
import { cardClass, primaryButtonClass, secondaryButtonClass } from './classes'
import { pendingConfirmation } from './confirm'

const { t } = useI18n()

function close(open: boolean) {
  if (!open) pendingConfirmation.value?.answer(false)
}
</script>

<template>
  <AlertDialogRoot :open="pendingConfirmation !== null" @update:open="close">
    <AlertDialogPortal>
      <AlertDialogOverlay class="animate-fade fixed inset-0 z-50 bg-scrim/40" />
      <AlertDialogContent
        v-if="pendingConfirmation"
        :class="[
          'animate-pop',
          cardClass,
          'fixed top-1/2 left-1/2 z-50 w-[calc(100%-2rem)] max-w-md -translate-x-1/2 -translate-y-1/2 p-6',
        ]"
      >
        <AlertDialogTitle class="text-base font-semibold">
          {{ t('common.confirmTitle') }}
        </AlertDialogTitle>
        <AlertDialogDescription class="mt-2 text-sm whitespace-pre-line text-secondary">
          {{ pendingConfirmation.message }}
        </AlertDialogDescription>
        <div class="mt-6 flex justify-end gap-2">
          <AlertDialogCancel :class="secondaryButtonClass">{{
            t('common.cancel')
          }}</AlertDialogCancel>
          <button
            type="button"
            :class="[
              primaryButtonClass,
              pendingConfirmation.destructive === true
                ? 'bg-danger-solid hover:bg-danger-solid/90 focus-visible:outline-danger'
                : '',
            ]"
            @click="pendingConfirmation.answer(true)"
          >
            {{ pendingConfirmation.action }}
          </button>
        </div>
      </AlertDialogContent>
    </AlertDialogPortal>
  </AlertDialogRoot>
</template>
