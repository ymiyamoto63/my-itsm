<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { cardClass, secondaryButtonClass } from '@/shared/ui/classes'

const { t } = useI18n()
</script>

<template>
  <section :class="[cardClass, 'space-y-3 p-5']" aria-labelledby="data-export-title">
    <h2 id="data-export-title" class="text-base font-semibold">
      {{ t('branding.export.title') }}
    </h2>
    <p class="text-sm text-slate-600 dark:text-slate-300">{{ t('branding.export.lead') }}</p>
    <a href="api/settings/export" download :class="secondaryButtonClass">
      {{ t('branding.export.download') }}
    </a>
  </section>
</template>
