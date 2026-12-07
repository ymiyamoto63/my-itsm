<script setup lang="ts">
import { useQueryClient } from '@tanstack/vue-query'
import { ServiceDeskName } from '@/features/platform/branding'
import { useI18n } from 'vue-i18n'
import { useRoute, useRouter } from 'vue-router'
import { useSignUpPolicy } from './account-setup'
import { currentUserQuery, homeRouteOf } from './current-user'
import SignInForm from './SignInForm.vue'

const { t } = useI18n()
const route = useRoute()
const router = useRouter()
const queryClient = useQueryClient()
const signUpPolicy = useSignUpPolicy()
const showDevAccounts = import.meta.env.DEV
const devAccounts = ['admin@example.com', 'agent@example.com', 'customer@example.com']

function isInternalPath(value: unknown): value is string {
  return typeof value === 'string' && value.startsWith('/') && !value.startsWith('//')
}

async function goToRequestedPage() {
  const redirect = route.query.redirect
  await router.replace(
    isInternalPath(redirect)
      ? redirect
      : {
          name: homeRouteOf(
            queryClient.getQueryData(currentUserQuery.queryKey)?.role ?? 'CUSTOMER',
          ),
        },
  )
}
</script>

<template>
  <main class="flex min-h-dvh items-center justify-center px-4 py-12">
    <div class="w-full max-w-sm">
      <div class="mb-8 text-center">
        <p class="text-sm font-semibold tracking-wide text-brand-600"><ServiceDeskName /></p>
        <h1 class="mt-2 text-2xl font-bold">{{ t('auth.title') }}</h1>
        <p class="mt-1 text-sm text-slate-500 dark:text-slate-400">{{ t('auth.subtitle') }}</p>
      </div>
      <div
        class="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm dark:border-slate-800 dark:bg-slate-900"
      >
        <SignInForm @signed-in="goToRequestedPage" />
      </div>
      <p class="mt-4 flex justify-center gap-4 text-sm">
        <RouterLink :to="{ name: 'password-reset' }" class="text-brand-600 hover:underline">
          {{ t('auth.forgot') }}
        </RouterLink>
        <RouterLink
          v-if="signUpPolicy.data.value?.open"
          :to="{ name: 'sign-up' }"
          class="text-brand-600 hover:underline"
        >
          {{ t('auth.signUp') }}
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
