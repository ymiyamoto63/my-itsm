<script setup lang="ts">
import { ServiceDeskName } from '@/features/platform/branding'
import { computed, ref } from 'vue'
import { HttpError } from '@/shared/api/http'
import { useI18n } from 'vue-i18n'
import { inputClass, primaryButtonClass } from '@/shared/ui/classes'
import QueryState from '@/shared/ui/QueryState.vue'
import { useSignUp, useSignUpPolicy } from './account-setup'

const { t } = useI18n()
const policy = useSignUpPolicy()
const signUp = useSignUp()
const failure = computed(() => {
  const error = signUp.error.value
  if (error === null) return null
  return error instanceof HttpError && error.status === 429
    ? t('signUp.tooMany')
    : t('signUp.failed')
})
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
        <p class="text-sm font-semibold tracking-wide text-primary"><ServiceDeskName /></p>
        <h1 class="mt-2 text-2xl font-bold">{{ t('signUp.title') }}</h1>
        <p class="mt-1 text-sm text-muted">{{ t('signUp.lead') }}</p>
      </div>
      <div class="rounded-2xl border border-line bg-surface p-6 shadow-sm">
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
            <p v-if="failure" role="alert" class="text-sm text-danger">
              {{ failure }}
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
        <RouterLink :to="{ name: 'sign-in' }" class="text-primary hover:underline">
          {{ t('passwordReset.back') }}
        </RouterLink>
      </p>
    </div>
  </main>
</template>
