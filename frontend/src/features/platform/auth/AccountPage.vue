<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { HttpError } from '@/shared/api/http'
import { cardClass, inputClass, primaryButtonClass } from '@/shared/ui/classes'
import ApiTokensPanel from './ApiTokensPanel.vue'
import { passwordMinLength, passwordProblem, useChangePassword } from './account-setup'
import { useCurrentUser, useRename } from './current-user'

const { t } = useI18n()
const { data: user } = useCurrentUser()
const rename = useRename()
const changePassword = useChangePassword()

const displayName = ref(user.value?.displayName ?? '')
watch(
  () => user.value?.displayName,
  (name) => {
    displayName.value = name ?? ''
  },
)
const renamed = ref(false)

const currentPassword = ref('')
const password = ref('')
const confirmation = ref('')
const touched = ref(false)
const changed = ref(false)
const problem = computed(() => passwordProblem(password.value, confirmation.value))
const passwordError = computed(() => {
  const failure = changePassword.error.value
  if (failure === null) return null
  return failure instanceof HttpError && failure.status === 400
    ? t('account.wrongPassword')
    : t('account.failed')
})

function saveName() {
  renamed.value = false
  rename.mutate(displayName.value.trim(), {
    onSuccess: () => {
      renamed.value = true
    },
  })
}

function savePassword() {
  touched.value = true
  changed.value = false
  if (problem.value !== null) return
  changePassword.mutate(
    { currentPassword: currentPassword.value, password: password.value },
    {
      onSuccess: () => {
        changed.value = true
        touched.value = false
        currentPassword.value = ''
        password.value = ''
        confirmation.value = ''
      },
    },
  )
}
import AppPage from '@/shared/ui/AppPage.vue'
</script>

<template>
  <AppPage v-if="user" width="narrow" :title="t('account.title')">
    <div class="mt-6 space-y-6">
      <form :class="[cardClass, 'space-y-4 p-5']" @submit.prevent="saveName">
        <h2 class="text-base font-semibold">{{ t('account.profile') }}</h2>
        <div class="space-y-1.5">
          <label for="account-email" class="block text-sm font-medium">{{
            t('account.email')
          }}</label>
          <input id="account-email" :value="user.email" readonly :class="inputClass" />
        </div>
        <div class="space-y-1.5">
          <label for="account-display-name" class="block text-sm font-medium">
            {{ t('account.displayName') }}
          </label>
          <input id="account-display-name" v-model="displayName" :class="inputClass" />
        </div>
        <p v-if="rename.error.value" role="alert" class="text-sm text-red-600 dark:text-red-400">
          {{ t('account.failed') }}
        </p>
        <div class="flex items-center gap-3">
          <button
            type="submit"
            :class="primaryButtonClass"
            :disabled="
              displayName.trim() === '' ||
              displayName.trim() === user.displayName ||
              rename.isPending.value
            "
          >
            {{ t('account.rename') }}
          </button>
          <p v-if="renamed" role="status" class="text-sm text-slate-600 dark:text-slate-300">
            {{ t('account.renamed') }}
          </p>
        </div>
      </form>

      <form :class="[cardClass, 'space-y-4 p-5']" novalidate @submit.prevent="savePassword">
        <h2 class="text-base font-semibold">{{ t('account.password') }}</h2>
        <input
          type="email"
          autocomplete="username"
          :aria-label="t('account.email')"
          :value="user.email"
          hidden
          readonly
        />
        <div class="space-y-1.5">
          <label for="current-password" class="block text-sm font-medium">
            {{ t('account.currentPassword') }}
          </label>
          <input
            id="current-password"
            v-model="currentPassword"
            type="password"
            autocomplete="current-password"
            :class="inputClass"
          />
        </div>
        <div class="space-y-1.5">
          <label for="account-new-password" class="block text-sm font-medium">
            {{ t('account.newPassword') }}
          </label>
          <input
            id="account-new-password"
            v-model="password"
            type="password"
            autocomplete="new-password"
            :class="inputClass"
          />
          <p class="text-xs text-slate-500 dark:text-slate-400">
            {{ t('accountSetup.rule', { count: passwordMinLength }) }}
          </p>
        </div>
        <div class="space-y-1.5">
          <label for="account-confirm-password" class="block text-sm font-medium">
            {{ t('account.confirmation') }}
          </label>
          <input
            id="account-confirm-password"
            v-model="confirmation"
            type="password"
            autocomplete="new-password"
            :class="inputClass"
          />
        </div>
        <p
          v-if="touched && problem !== null"
          role="alert"
          class="text-sm text-red-600 dark:text-red-400"
        >
          {{ t(`accountSetup.problems.${problem}`, { count: passwordMinLength }) }}
        </p>
        <p v-else-if="passwordError" role="alert" class="text-sm text-red-600 dark:text-red-400">
          {{ passwordError }}
        </p>
        <div class="flex items-center gap-3">
          <button
            type="submit"
            :class="primaryButtonClass"
            :disabled="currentPassword === '' || changePassword.isPending.value"
          >
            {{ t('account.changePassword') }}
          </button>
          <p v-if="changed" role="status" class="text-sm text-slate-600 dark:text-slate-300">
            {{ t('account.changed') }}
          </p>
        </div>
      </form>

      <ApiTokensPanel />
    </div>
  </AppPage>
</template>
