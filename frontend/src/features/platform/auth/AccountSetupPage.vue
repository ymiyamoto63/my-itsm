<script setup lang="ts">
import { ServiceDeskName } from '@/features/platform/branding'
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRoute, useRouter } from 'vue-router'
import { inputClass, primaryButtonClass } from '@/shared/ui/classes'
import QueryState from '@/shared/ui/QueryState.vue'
import {
  passwordMinLength,
  passwordProblem,
  useAccountSetup,
  useSetPassword,
} from './account-setup'
import { useSignIn } from './current-user'

const { t } = useI18n()
const route = useRoute()
const router = useRouter()
const token = computed(() => String(route.params.token))
const setup = useAccountSetup(token)
const setPassword = useSetPassword()
const signIn = useSignIn()
const password = ref('')
const confirmation = ref('')
const touched = ref(false)

const problem = computed(() => passwordProblem(password.value, confirmation.value))
const failed = computed(() => setPassword.error.value !== null || signIn.error.value !== null)
const pending = computed(() => setPassword.isPending.value || signIn.isPending.value)

async function submit() {
  touched.value = true
  const account = setup.data.value
  if (problem.value !== null || account === undefined) return
  await setPassword.mutateAsync({ token: token.value, password: password.value })
  await signIn.mutateAsync({ email: account.email, password: password.value })
  await router.replace('/')
}
</script>

<template>
  <main class="flex min-h-dvh items-center justify-center px-4 py-12">
    <div class="w-full max-w-sm">
      <div class="mb-8 text-center">
        <p class="text-sm font-semibold tracking-wide text-brand-600"><ServiceDeskName /></p>
        <h1 class="mt-2 text-2xl font-bold">{{ t('accountSetup.title') }}</h1>
      </div>
      <div
        class="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm dark:border-slate-800 dark:bg-slate-900"
      >
        <QueryState :queries="[setup]" :not-found="t('accountSetup.invalidLink')">
          <form
            v-if="setup.data.value"
            class="space-y-5"
            novalidate
            @submit.prevent="submit().catch(() => {})"
          >
            <p class="text-sm">
              {{ t('accountSetup.greeting', { name: setup.data.value.displayName }) }}
            </p>
            <input
              type="email"
              autocomplete="username"
              :value="setup.data.value.email"
              readonly
              :aria-label="t('auth.email')"
              :class="inputClass"
            />
            <div class="space-y-1.5">
              <label for="new-password" class="block text-sm font-medium">
                {{ t('accountSetup.password') }}
              </label>
              <input
                id="new-password"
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
              <label for="confirm-password" class="block text-sm font-medium">
                {{ t('accountSetup.confirmation') }}
              </label>
              <input
                id="confirm-password"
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
            <p v-else-if="failed" role="alert" class="text-sm text-red-600 dark:text-red-400">
              {{ t('accountSetup.failed') }}
            </p>
            <button type="submit" :class="[primaryButtonClass, 'w-full']" :disabled="pending">
              {{ t('accountSetup.submit') }}
            </button>
          </form>
        </QueryState>
      </div>
    </div>
  </main>
</template>
