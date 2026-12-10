<script setup lang="ts">
import { ServiceDeskName } from '@/features/platform/branding'
import { computed, ref } from 'vue'
import { HttpError } from '@/shared/api/http'
import { useI18n } from 'vue-i18n'
import { inputClass, primaryButtonClass } from '@/shared/ui/classes'
import { useRequestReset } from './account-setup'

const { t } = useI18n()
const email = ref('')
const sentTo = ref<string>()
const requestReset = useRequestReset()
const failure = computed(() => {
  const error = requestReset.error.value
  if (error === null) return null
  return error instanceof HttpError && error.status === 429
    ? t('passwordReset.tooMany')
    : t('passwordReset.failed')
})

function submit() {
  const address = email.value.trim()
  requestReset.mutate(address, {
    onSuccess: () => {
      sentTo.value = address
    },
  })
}
</script>

<template>
  <main class="flex min-h-dvh items-center justify-center px-4 py-12">
    <div class="w-full max-w-sm">
      <div class="mb-8 text-center">
        <p class="text-sm font-semibold tracking-wide text-primary"><ServiceDeskName /></p>
        <h1 class="mt-2 text-2xl font-bold">{{ t('passwordReset.title') }}</h1>
        <p class="mt-1 text-sm text-muted">{{ t('passwordReset.lead') }}</p>
      </div>
      <div class="rounded-2xl border border-line bg-surface p-6 shadow-sm">
        <p v-if="sentTo" role="status" class="text-sm">
          {{ t('passwordReset.sent', { email: sentTo }) }}
        </p>
        <form v-else class="space-y-5" novalidate @submit.prevent="submit">
          <div class="space-y-1.5">
            <label for="reset-email" class="block text-sm font-medium">{{ t('auth.email') }}</label>
            <input
              id="reset-email"
              v-model="email"
              type="email"
              autocomplete="username"
              :class="inputClass"
            />
          </div>
          <p v-if="failure" role="alert" class="text-sm text-danger">
            {{ failure }}
          </p>
          <button
            type="submit"
            :class="[primaryButtonClass, 'w-full']"
            :disabled="email.trim() === '' || requestReset.isPending.value"
          >
            {{ t('passwordReset.submit') }}
          </button>
        </form>
      </div>
      <p class="mt-6 text-center text-sm">
        <RouterLink :to="{ name: 'sign-in' }" class="text-primary hover:underline">
          {{ t('passwordReset.back') }}
        </RouterLink>
      </p>
    </div>
  </main>
</template>
