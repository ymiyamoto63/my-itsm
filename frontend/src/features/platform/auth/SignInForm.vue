<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { HttpError } from '@/shared/api/http'
import { useSignIn } from './current-user'

const emit = defineEmits<{ signedIn: [] }>()

const { t } = useI18n()
const email = ref('')
const password = ref('')
const signIn = useSignIn()

const errorMessage = computed(() => {
  const error = signIn.error.value
  if (error === null) return null
  return error instanceof HttpError && error.status === 401
    ? t('auth.invalidCredentials')
    : t('auth.unexpectedError')
})

function submit() {
  signIn.mutate(
    { email: email.value, password: password.value },
    {
      onSuccess: () => {
        emit('signedIn')
      },
    },
  )
}
</script>

<template>
  <form class="space-y-5" novalidate @submit.prevent="submit">
    <div class="space-y-1.5">
      <label for="email" class="block text-sm font-medium">{{ t('auth.email') }}</label>
      <input
        id="email"
        v-model="email"
        type="email"
        autocomplete="username"
        required
        autofocus
        class="block w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm shadow-xs outline-none transition focus:border-brand-500 focus:ring-3 focus:ring-brand-500/20 dark:border-slate-700 dark:bg-slate-900"
      />
    </div>
    <div class="space-y-1.5">
      <label for="password" class="block text-sm font-medium">{{ t('auth.password') }}</label>
      <input
        id="password"
        v-model="password"
        type="password"
        autocomplete="current-password"
        required
        class="block w-full rounded-lg border border-slate-300 bg-white px-3 py-2 text-sm shadow-xs outline-none transition focus:border-brand-500 focus:ring-3 focus:ring-brand-500/20 dark:border-slate-700 dark:bg-slate-900"
      />
    </div>
    <p
      v-if="errorMessage"
      role="alert"
      class="rounded-lg bg-red-50 px-3 py-2 text-sm text-red-700 dark:bg-red-950/50 dark:text-red-300"
    >
      {{ errorMessage }}
    </p>
    <button
      type="submit"
      :disabled="signIn.isPending.value"
      class="flex w-full justify-center rounded-lg bg-brand-600 px-3 py-2 text-sm font-semibold text-white shadow-xs transition hover:bg-brand-700 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-brand-600 disabled:cursor-wait disabled:opacity-70"
    >
      {{ signIn.isPending.value ? t('auth.submitting') : t('auth.submit') }}
    </button>
  </form>
</template>
