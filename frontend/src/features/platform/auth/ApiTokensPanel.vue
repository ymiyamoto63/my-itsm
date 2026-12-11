<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { formatDateTime } from '@/features/service-desk/request'
import CopyField from '@/shared/ui/CopyField.vue'
import QueryState from '@/shared/ui/QueryState.vue'
import { cardClass, inputClass, primaryButtonClass, quietButtonClass } from '@/shared/ui/classes'
import {
  type ApiToken,
  defaultTokenLifetime,
  maxApiTokens,
  tokenLifetimes,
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
const lifetimeDays = ref<number>(defaultTokenLifetime)
const issued = ref<{ name: string; secret: string } | null>(null)
const full = computed(() => (tokens.data.value?.length ?? 0) >= maxApiTokens)

function submit() {
  issued.value = null
  issue.mutate(
    { name: name.value.trim(), lifetimeDays: lifetimeDays.value },
    {
      onSuccess: (result) => {
        issued.value = { name: result.token.name, secret: result.secret }
        name.value = ''
      },
    },
  )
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
    <p class="text-sm text-secondary">{{ t('account.tokens.lead') }}</p>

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
      <div class="space-y-1.5">
        <label for="api-token-lifetime" class="block text-sm font-medium">
          {{ t('account.tokens.lifetime') }}
        </label>
        <select id="api-token-lifetime" v-model="lifetimeDays" :class="inputClass">
          <option v-for="days in tokenLifetimes" :key="days" :value="days">
            {{ t('account.tokens.days', { count: days }) }}
          </option>
        </select>
      </div>
      <button
        type="submit"
        :class="primaryButtonClass"
        :disabled="name.trim() === '' || full || issue.isPending.value"
      >
        {{ t('account.tokens.issue') }}
      </button>
    </form>
    <p v-if="full" class="text-sm text-secondary">
      {{ t('account.tokens.limit', { count: maxApiTokens }) }}
    </p>
    <p v-if="issue.error.value" role="alert" class="text-sm text-danger">
      {{ t('account.tokens.failed') }}
    </p>
    <div v-if="issued" role="status" class="space-y-2 rounded-lg bg-primary-soft p-3 text-sm">
      <p>{{ t('account.tokens.issued', { name: issued.name }) }}</p>
      <CopyField :value="issued.secret" :label="t('account.tokens.secret')" />
    </div>

    <QueryState :queries="[tokens]">
      <template v-if="tokens.data.value">
        <p v-if="tokens.data.value.length === 0" class="text-sm text-muted">
          {{ t('account.tokens.none') }}
        </p>
        <ul v-else class="divide-y divide-line">
          <li
            v-for="token in tokens.data.value"
            :key="token.id"
            class="flex flex-wrap items-center justify-between gap-2 py-2"
          >
            <div class="min-w-0">
              <p class="truncate text-sm font-medium">
                {{ token.name }}
                <span v-if="token.scope === 'MCP_TOOLS'" class="ml-1 text-xs text-secondary">
                  {{ t('account.tokens.mcpOnly') }}
                </span>
              </p>
              <p class="text-xs text-muted">
                {{ t('account.tokens.createdAt', { date: formatDateTime(token.createdAt) }) }}
                ·
                {{ t('account.tokens.expiresAt', { date: formatDateTime(token.expiresAt) }) }}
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
        <p v-if="revoke.isError.value" role="alert" class="text-sm text-danger">
          {{ t('account.tokens.revokeFailed') }}
        </p>
      </template>
    </QueryState>
  </section>
</template>
