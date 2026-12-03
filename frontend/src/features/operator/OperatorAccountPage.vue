<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { HttpError } from '@/shared/api/http'
import { cardClass, inputClass, primaryButtonClass } from '@/shared/ui/classes'
import { useChangeOperatorPassword } from './api'

const minimumLength = 10

const { t } = useI18n()
const change = useChangeOperatorPassword()
const currentPassword = ref('')
const password = ref('')
const changed = ref(false)

const errorMessage = computed(() => {
  const error = change.error.value
  if (error === null) return null
  return error instanceof HttpError && error.status === 400
    ? t('operator.account.wrong')
    : t('common.saveFailed')
})

function submit() {
  changed.value = false
  change.mutate(
    { currentPassword: currentPassword.value, password: password.value },
    {
      onSuccess: () => {
        changed.value = true
        currentPassword.value = ''
        password.value = ''
      },
    },
  )
}
</script>

<template>
  <div class="mx-auto max-w-md space-y-6 px-4 py-8">
    <h1 class="text-xl font-bold">{{ t('operator.account.title') }}</h1>
    <form :class="[cardClass, 'space-y-5 p-5']" @submit.prevent="submit">
      <div class="space-y-1.5">
        <label for="operator-current-password" class="block text-sm font-medium">
          {{ t('operator.account.current') }}
        </label>
        <input
          id="operator-current-password"
          v-model="currentPassword"
          type="password"
          autocomplete="current-password"
          :class="inputClass"
        />
      </div>
      <div class="space-y-1.5">
        <label for="operator-new-password" class="block text-sm font-medium">
          {{ t('operator.account.password') }}
        </label>
        <input
          id="operator-new-password"
          v-model="password"
          type="password"
          autocomplete="new-password"
          :class="inputClass"
        />
        <p class="text-xs text-slate-500 dark:text-slate-400">
          {{ t('operator.account.rule', { count: minimumLength }) }}
        </p>
      </div>
      <p v-if="errorMessage" role="alert" class="text-sm text-red-600 dark:text-red-400">
        {{ errorMessage }}
      </p>
      <p v-if="changed" role="status" class="text-sm text-emerald-700 dark:text-emerald-300">
        {{ t('operator.account.changed') }}
      </p>
      <button
        type="submit"
        :class="primaryButtonClass"
        :disabled="
          currentPassword === '' || [...password].length < minimumLength || change.isPending.value
        "
      >
        {{ t('operator.account.submit') }}
      </button>
    </form>
  </div>
</template>
