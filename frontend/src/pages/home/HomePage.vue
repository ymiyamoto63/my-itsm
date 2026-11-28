<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { useCurrentUser } from '@/features/auth/current-user'

const { t } = useI18n()
const { data: user } = useCurrentUser()
</script>

<template>
  <section v-if="user" class="mx-auto max-w-5xl px-6 py-10">
    <h1 class="text-2xl font-bold">{{ t('home.greeting', { name: user.displayName }) }}</h1>
    <p class="mt-2 text-slate-500 dark:text-slate-400">{{ t('home.comingSoon') }}</p>
  </section>
</template>
