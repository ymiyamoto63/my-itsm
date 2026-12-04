<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import CopyField from '@/shared/ui/CopyField.vue'
import type { Invitation } from './api'

defineProps<{ invitation: Invitation }>()

const { t } = useI18n()
</script>

<template>
  <div role="status" class="space-y-2 rounded-lg bg-brand-50 p-3 text-sm dark:bg-brand-500/10">
    <p>{{ t('userAdmin.invite.sent', { name: invitation.user.displayName }) }}</p>
    <CopyField :value="invitation.link" :label="t('userAdmin.invite.link')" />
  </div>
</template>
