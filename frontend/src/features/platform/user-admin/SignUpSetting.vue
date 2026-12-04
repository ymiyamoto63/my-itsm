<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { useSignUpPolicy } from '@/features/platform/auth'
import { cardClass } from '@/shared/ui/classes'
import { useSetSignUp } from './api'

const { t } = useI18n()
const policy = useSignUpPolicy()
const setSignUp = useSetSignUp()

function toggle(event: Event) {
  setSignUp.mutate((event.target as HTMLInputElement).checked)
}
</script>

<template>
  <section :class="[cardClass, 'space-y-2 p-5']" aria-labelledby="sign-up-title">
    <h2 id="sign-up-title" class="text-base font-semibold">{{ t('userAdmin.signUp.title') }}</h2>
    <label class="flex items-center gap-2 text-sm font-medium">
      <input
        type="checkbox"
        :checked="policy.data.value?.open === true"
        :disabled="policy.data.value === undefined || setSignUp.isPending.value"
        @change="toggle"
      />
      {{ t('userAdmin.signUp.open') }}
    </label>
    <p class="text-xs text-slate-500 dark:text-slate-400">{{ t('userAdmin.signUp.hint') }}</p>
    <p v-if="setSignUp.error.value" role="alert" class="text-sm text-red-600 dark:text-red-400">
      {{ t('userAdmin.signUp.failed') }}
    </p>
  </section>
</template>
