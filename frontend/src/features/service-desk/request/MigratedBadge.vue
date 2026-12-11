<script setup lang="ts">
import { useI18n } from 'vue-i18n'

const { t } = useI18n()
</script>

<template>
  <span
    class="inline-block rounded-full bg-primary-soft px-2 py-0.5 text-xs font-medium text-primary-strong"
  >
    {{ t('request.migrated') }}
  </span>
</template>
