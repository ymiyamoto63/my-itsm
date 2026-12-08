<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import AppIcon from '@/shared/ui/AppIcon.vue'

defineProps<{ url: string; department: string }>()

const { t } = useI18n()
</script>

<template>
  <a
    :href="url"
    target="_blank"
    rel="noopener noreferrer"
    class="inline-flex items-center gap-1 text-sm font-medium text-primary-strong hover:underline"
    :aria-label="t('department.portal.openLabel', { name: department })"
  >
    {{ t('department.portal.open') }}
    <AppIcon name="external-link" class="size-4" />
  </a>
</template>
