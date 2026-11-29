<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { useRoute, useRouter } from 'vue-router'
import SignInForm from './SignInForm.vue'

const { t } = useI18n()
const route = useRoute()
const router = useRouter()
const showDevAccounts = import.meta.env.DEV
const devAccounts = ['admin@example.com', 'agent@example.com', 'customer@example.com']

function internalPath(value: unknown): string {
  return typeof value === 'string' && value.startsWith('/') && !value.startsWith('//') ? value : '/'
}

async function goToRequestedPage() {
  await router.replace(internalPath(route.query.redirect))
}
</script>

<template>
  <main class="flex min-h-dvh items-center justify-center px-4 py-12">
    <div class="w-full max-w-sm">
      <div class="mb-8 text-center">
        <p class="text-sm font-semibold tracking-wide text-brand-600">{{ t('app.name') }}</p>
        <h1 class="mt-2 text-2xl font-bold">{{ t('auth.title') }}</h1>
        <p class="mt-1 text-sm text-slate-500 dark:text-slate-400">{{ t('auth.subtitle') }}</p>
      </div>
      <div
        class="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm dark:border-slate-800 dark:bg-slate-900"
      >
        <SignInForm @signed-in="goToRequestedPage" />
      </div>
      <p class="mt-4 text-center text-sm">
        <RouterLink :to="{ name: 'password-reset' }" class="text-brand-600 hover:underline">
          {{ t('auth.forgot') }}
        </RouterLink>
      </p>
      <div v-if="showDevAccounts" class="mt-6 text-xs text-slate-500 dark:text-slate-400">
        <p class="font-medium">{{ t('auth.devAccounts') }}</p>
        <ul class="mt-1 space-y-0.5 font-mono">
          <li v-for="account in devAccounts" :key="account">{{ account }}</li>
        </ul>
      </div>
    </div>
  </main>
</template>
