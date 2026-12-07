<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { formatDateTime } from '@/features/service-desk/request'
import CopyField from '@/shared/ui/CopyField.vue'
import QueryState from '@/shared/ui/QueryState.vue'
import { cardClass, inputClass, primaryButtonClass, quietButtonClass } from '@/shared/ui/classes'
import {
  type ApiToken,
  maxApiTokens,
  useApiTokens,
  useIssueApiToken,
  useRevokeApiToken,
} from './api-tokens'
import { confirmAction } from '@/shared/ui/confirm'
import { notify } from '@/shared/ui/toast'

const { t } = useI18n()
const tokens = useApiTokens()
const issue = useIssueApiToken()
const revoke = useRevokeApiToken()

const name = ref('')
const issued = ref<{ name: string; secret: string } | null>(null)
const full = computed(() => (tokens.data.value?.length ?? 0) >= maxApiTokens)

function submit() {
  issued.value = null
  issue.mutate(name.value.trim(), {
    onSuccess: (result) => {
      issued.value = { name: result.token.name, secret: result.secret }
      name.value = ''
    },
  })
}

async function revokeToken(token: ApiToken) {
  const confirmed = await confirmAction({
    message: t('account.tokens.revokeConfirm', { name: token.name }),
    action: t('account.tokens.revoke'),
    destructive: true,
  })
  if (!confirmed) return
  revoke.mutate(token.id, {
    onSuccess: () => {
      notify(t('account.tokens.revoked', { name: token.name }))
    },
  })
}
</script>

<template>
  <section :class="[cardClass, 'space-y-4 p-5']" aria-labelledby="api-tokens-title">
    <h2 id="api-tokens-title" class="text-base font-semibold">{{ t('account.tokens.title') }}</h2>
    <p class="text-sm text-slate-600 dark:text-slate-300">{{ t('account.tokens.lead') }}</p>

    <form class="flex flex-wrap items-end gap-2" @submit.prevent="submit">
      <div class="min-w-48 flex-1 space-y-1.5">
        <label for="api-token-name" class="block text-sm font-medium">
          {{ t('account.tokens.name') }}
        </label>
        <input
          id="api-token-name"
          v-model="name"
          maxlength="100"
          :placeholder="t('account.tokens.namePlaceholder')"
          :class="inputClass"
        />
      </div>
      <button
        type="submit"
        :class="primaryButtonClass"
        :disabled="name.trim() === '' || full || issue.isPending.value"
      >
        {{ t('account.tokens.issue') }}
      </button>
    </form>
    <p v-if="full" class="text-sm text-slate-600 dark:text-slate-300">
      {{ t('account.tokens.limit', { count: maxApiTokens }) }}
    </p>
    <p v-if="issue.error.value" role="alert" class="text-sm text-red-600 dark:text-red-400">
      {{ t('account.tokens.failed') }}
    </p>
    <div
      v-if="issued"
      role="status"
      class="space-y-2 rounded-lg bg-brand-50 p-3 text-sm dark:bg-brand-500/10"
    >
      <p>{{ t('account.tokens.issued', { name: issued.name }) }}</p>
      <CopyField :value="issued.secret" :label="t('account.tokens.secret')" />
    </div>

    <QueryState :queries="[tokens]">
      <template v-if="tokens.data.value">
        <p v-if="tokens.data.value.length === 0" class="text-sm text-slate-500 dark:text-slate-400">
          {{ t('account.tokens.none') }}
        </p>
        <ul v-else class="divide-y divide-slate-200 dark:divide-slate-700">
          <li
            v-for="token in tokens.data.value"
            :key="token.id"
            class="flex flex-wrap items-center justify-between gap-2 py-2"
          >
            <div class="min-w-0">
              <p class="truncate text-sm font-medium">{{ token.name }}</p>
              <p class="text-xs text-slate-500 dark:text-slate-400">
                {{ t('account.tokens.createdAt', { date: formatDateTime(token.createdAt) }) }}
                ·
                {{
                  token.lastUsedAt === null
                    ? t('account.tokens.neverUsed')
                    : t('account.tokens.lastUsedAt', { date: formatDateTime(token.lastUsedAt) })
                }}
              </p>
            </div>
            <button
              type="button"
              :class="quietButtonClass"
              :aria-label="`${t('account.tokens.revoke')}: ${token.name}`"
              :disabled="revoke.isPending.value"
              @click="revokeToken(token)"
            >
              {{ t('account.tokens.revoke') }}
            </button>
          </li>
        </ul>
        <p v-if="revoke.isError.value" role="alert" class="text-sm text-red-600 dark:text-red-400">
          {{ t('account.tokens.revokeFailed') }}
        </p>
      </template>
    </QueryState>
  </section>
</template>
