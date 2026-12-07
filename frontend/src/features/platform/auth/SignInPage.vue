<script setup lang="ts">
import { useQueryClient } from '@tanstack/vue-query'
import { BrandMark, ServiceDeskName } from '@/features/platform/branding'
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
  <main class="grid min-h-dvh lg:grid-cols-[minmax(0,5fr)_minmax(0,6fr)]">
    <aside
      class="relative flex flex-col justify-between overflow-hidden bg-primary-deep px-6 py-5 text-on-accent lg:p-12"
      data-test="sign-in-brand"
    >
      <p class="flex items-center gap-3 text-lg font-semibold">
        <BrandMark class="size-9! rounded-lg! bg-on-accent/15!" />
        <ServiceDeskName />
      </p>
      <div class="hidden lg:block">
        <p class="text-3xl leading-snug font-bold">{{ t('auth.brandHeadline') }}</p>
        <p class="mt-3 max-w-md text-on-accent/85">{{ t('auth.brandLead') }}</p>
      </div>
      <span
        aria-hidden="true"
        class="pointer-events-none absolute -right-24 hidden lg:block -bottom-24 size-96 rounded-full bg-on-accent/5"
      />
    </aside>
    <div class="flex items-center justify-center px-4 py-12">
      <div class="w-full max-w-sm">
        <div class="mb-8 text-center">
          <h1 class="text-2xl font-bold">{{ t('auth.title') }}</h1>
          <p class="mt-1 text-sm text-muted">{{ t('auth.subtitle') }}</p>
        </div>
        <div class="rounded-2xl border border-line bg-surface p-6 shadow-sm">
          <SignInForm @signed-in="goToRequestedPage" />
        </div>
        <p class="mt-4 flex justify-center gap-4 text-sm">
          <RouterLink :to="{ name: 'password-reset' }" class="text-primary hover:underline">
            {{ t('auth.forgot') }}
          </RouterLink>
          <RouterLink
            v-if="signUpPolicy.data.value?.open"
            :to="{ name: 'sign-up' }"
            class="text-primary hover:underline"
          >
            {{ t('auth.signUp') }}
          </RouterLink>
        </p>
        <div v-if="showDevAccounts" class="mt-6 text-xs text-muted">
          <p class="font-medium">{{ t('auth.devAccounts') }}</p>
          <ul class="mt-1 space-y-0.5 font-mono">
            <li v-for="account in devAccounts" :key="account">{{ account }}</li>
          </ul>
        </div>
      </div>
    </div>
  </main>
</template>
