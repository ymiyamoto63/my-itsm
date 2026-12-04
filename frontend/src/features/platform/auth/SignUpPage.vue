<script setup lang="ts">
import { ServiceDeskName } from '@/features/platform/branding'
import { ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { inputClass, primaryButtonClass } from '@/shared/ui/classes'
import QueryState from '@/shared/ui/QueryState.vue'
import { useSignUp, useSignUpPolicy } from './account-setup'

const { t } = useI18n()
const policy = useSignUpPolicy()
const signUp = useSignUp()
const email = ref('')
const displayName = ref('')
const sentTo = ref<string>()

function submit() {
  const address = email.value.trim()
  signUp.mutate(
    { email: address, displayName: displayName.value.trim() },
    {
      onSuccess: () => {
        sentTo.value = address
      },
    },
  )
}
</script>

<template>
  <main class="flex min-h-dvh items-center justify-center px-4 py-12">
    <div class="w-full max-w-sm">
      <div class="mb-8 text-center">
        <p class="text-sm font-semibold tracking-wide text-brand-600"><ServiceDeskName /></p>
        <h1 class="mt-2 text-2xl font-bold">{{ t('signUp.title') }}</h1>
        <p class="mt-1 text-sm text-slate-500 dark:text-slate-400">{{ t('signUp.lead') }}</p>
      </div>
      <div
        class="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm dark:border-slate-800 dark:bg-slate-900"
      >
        <QueryState :queries="[policy]">
          <p v-if="!policy.data.value?.open" class="text-sm">{{ t('signUp.closed') }}</p>
          <p v-else-if="sentTo" role="status" class="text-sm">
            {{ t('signUp.sent', { email: sentTo }) }}
          </p>
          <form v-else class="space-y-5" novalidate @submit.prevent="submit">
            <div class="space-y-1.5">
              <label for="sign-up-email" class="block text-sm font-medium">
                {{ t('auth.email') }}
              </label>
              <input
                id="sign-up-email"
                v-model="email"
                type="email"
                autocomplete="email"
                autofocus
                :class="inputClass"
              />
            </div>
            <div class="space-y-1.5">
              <label for="sign-up-name" class="block text-sm font-medium">
                {{ t('signUp.displayName') }}
              </label>
              <input
                id="sign-up-name"
                v-model="displayName"
                autocomplete="name"
                :class="inputClass"
              />
            </div>
            <p
              v-if="signUp.error.value"
              role="alert"
              class="text-sm text-red-600 dark:text-red-400"
            >
              {{ t('signUp.failed') }}
            </p>
            <button
              type="submit"
              :class="[primaryButtonClass, 'w-full']"
              :disabled="email.trim() === '' || displayName.trim() === '' || signUp.isPending.value"
            >
              {{ t('signUp.submit') }}
            </button>
          </form>
        </QueryState>
      </div>
      <p class="mt-6 text-center text-sm">
        <RouterLink :to="{ name: 'sign-in' }" class="text-brand-600 hover:underline">
          {{ t('passwordReset.back') }}
        </RouterLink>
      </p>
    </div>
  </main>
</template>
