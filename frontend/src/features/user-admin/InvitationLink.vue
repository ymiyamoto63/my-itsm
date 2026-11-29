<script setup lang="ts">
import { ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { inputClass, secondaryButtonClass } from '@/shared/ui/classes'
import type { Invitation } from './api'

const props = defineProps<{ invitation: Invitation }>()

const { t } = useI18n()
const copied = ref(false)

watch(
  () => props.invitation.link,
  () => {
    copied.value = false
  },
)

async function copyLink() {
  await navigator.clipboard.writeText(props.invitation.link)
  copied.value = true
}
</script>

<template>
  <div role="status" class="space-y-2 rounded-lg bg-brand-50 p-3 text-sm dark:bg-brand-500/10">
    <p>{{ t('userAdmin.invite.sent', { name: invitation.user.displayName }) }}</p>
    <div class="flex gap-2">
      <input
        :value="invitation.link"
        readonly
        :aria-label="t('userAdmin.invite.link')"
        :class="[inputClass, 'font-mono text-xs']"
        @focus="($event.target as HTMLInputElement).select()"
      />
      <button type="button" :class="[secondaryButtonClass, 'shrink-0']" @click="copyLink">
        {{ copied ? t('userAdmin.invite.copied') : t('userAdmin.invite.copy') }}
      </button>
    </div>
  </div>
</template>
