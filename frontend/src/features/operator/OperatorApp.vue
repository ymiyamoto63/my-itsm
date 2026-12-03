<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRoute, useRouter } from 'vue-router'
import { useOperator, useOperatorSignOut } from './api'

const { t } = useI18n()
const route = useRoute()
const router = useRouter()
const operator = useOperator()
const signOut = useOperatorSignOut()
const signedIn = computed(() => route.meta.operator === true && operator.data.value)

function leave() {
  signOut.mutate(undefined, {
    onSuccess: () => {
      void router.replace({ name: 'operator-sign-in' })
    },
  })
}
</script>

<template>
  <div class="min-h-dvh">
    <header
      v-if="signedIn"
      class="border-b border-slate-200 bg-white dark:border-slate-800 dark:bg-slate-900"
    >
      <div class="mx-auto flex max-w-5xl flex-wrap items-center gap-x-6 gap-y-2 px-4 py-3">
        <p class="flex items-center gap-2 text-sm font-semibold text-brand-600">
          <span
            aria-hidden="true"
            class="flex size-6 items-center justify-center rounded-md bg-brand-600 text-xs text-white"
            >m</span
          >
          {{ t('app.name') }} {{ t('operator.title') }}
        </p>
        <nav :aria-label="t('operator.title')" class="flex gap-4 text-sm">
          <RouterLink
            :to="{ name: 'operator-tenants' }"
            class="text-slate-600 hover:text-brand-600 dark:text-slate-300"
            active-class="font-semibold text-brand-600"
          >
            {{ t('operator.nav.tenants') }}
          </RouterLink>
          <RouterLink
            :to="{ name: 'operator-account' }"
            class="text-slate-600 hover:text-brand-600 dark:text-slate-300"
            active-class="font-semibold text-brand-600"
          >
            {{ t('operator.nav.account') }}
          </RouterLink>
        </nav>
        <div class="ml-auto flex items-center gap-3 text-sm">
          <span class="text-slate-500 dark:text-slate-400">{{
            operator.data.value?.displayName
          }}</span>
          <button
            type="button"
            class="text-brand-600 hover:underline"
            :disabled="signOut.isPending.value"
            @click="leave"
          >
            {{ t('operator.signOut') }}
          </button>
        </div>
      </div>
    </header>
    <RouterView />
  </div>
</template>
