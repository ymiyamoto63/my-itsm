<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRouter } from 'vue-router'
import { HttpError } from '@/shared/api/http'
import { cardClass, inputClass, primaryButtonClass } from '@/shared/ui/classes'
import { useOperatorSignIn } from './api'

const { t } = useI18n()
const router = useRouter()
const email = ref('')
const password = ref('')
const signIn = useOperatorSignIn()
const showDevAccount = import.meta.env.DEV

const errorMessage = computed(() => {
  const error = signIn.error.value
  if (error === null) return null
  return error instanceof HttpError && error.status === 401
    ? t('operator.signIn.invalid')
    : t('operator.signIn.failed')
})

function submit() {
  signIn.mutate(
    { email: email.value, password: password.value },
    {
      onSuccess: () => {
        void router.replace({ name: 'operator-tenants' })
      },
    },
  )
}
</script>

<template>
  <main class="flex min-h-dvh items-center justify-center px-4 py-12">
    <div class="w-full max-w-sm">
      <div class="mb-8 text-center">
        <p class="text-sm font-semibold tracking-wide text-brand-600">{{ t('app.name') }}</p>
        <h1 class="mt-2 text-2xl font-bold">{{ t('operator.signIn.title') }}</h1>
        <p class="mt-1 text-sm text-slate-500 dark:text-slate-400">
          {{ t('operator.signIn.subtitle') }}
        </p>
      </div>
      <form :class="[cardClass, 'space-y-5 p-6']" novalidate @submit.prevent="submit">
        <div class="space-y-1.5">
          <label for="operator-email" class="block text-sm font-medium">
            {{ t('operator.signIn.email') }}
          </label>
          <input
            id="operator-email"
            v-model="email"
            type="email"
            autocomplete="username"
            required
            :class="inputClass"
          />
        </div>
        <div class="space-y-1.5">
          <label for="operator-password" class="block text-sm font-medium">
            {{ t('operator.signIn.password') }}
          </label>
          <input
            id="operator-password"
            v-model="password"
            type="password"
            autocomplete="current-password"
            required
            :class="inputClass"
          />
        </div>
        <p v-if="errorMessage" role="alert" class="text-sm text-red-600 dark:text-red-400">
          {{ errorMessage }}
        </p>
        <button
          type="submit"
          :class="[primaryButtonClass, 'w-full justify-center']"
          :disabled="signIn.isPending.value"
        >
          {{ t('operator.signIn.submit') }}
        </button>
      </form>
      <p v-if="showDevAccount" class="mt-6 text-xs text-slate-500 dark:text-slate-400">
        {{ t('operator.signIn.devAccount') }}
      </p>
    </div>
  </main>
</template>
