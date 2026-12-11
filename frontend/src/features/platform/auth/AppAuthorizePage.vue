<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRoute } from 'vue-router'
import AppPage from '@/shared/ui/AppPage.vue'
import { cardClass, primaryButtonClass, quietButtonClass } from '@/shared/ui/classes'
import {
  authorizationQueryOf,
  isComplete,
  useAuthorizingClient,
  useDecideAuthorization,
} from './app-authorization'

const { t } = useI18n()
const route = useRoute()
const query = computed(() => authorizationQueryOf(route.query))
const client = useAuthorizingClient(query)
const decide = useDecideAuthorization(query)
const invalid = computed(() => !isComplete(query.value) || client.isError.value)

function answer(approved: boolean) {
  decide.mutate(approved, {
    onSuccess: (result) => {
      window.location.assign(result.redirectUri)
    },
  })
}
</script>

<template>
  <AppPage :title="t('appAuthorization.title')" width="narrow">
    <section :class="[cardClass, 'mt-6 space-y-4 p-5']" aria-live="polite">
      <p v-if="invalid" role="alert" class="text-sm text-danger">
        {{ t('appAuthorization.invalid') }}
      </p>
      <p v-else-if="client.isPending.value" class="text-sm text-muted">
        {{ t('common.loading') }}
      </p>
      <template v-else-if="client.data.value">
        <p class="text-base font-semibold" data-test="authorizing-client">
          {{ t('appAuthorization.question', { name: client.data.value.name }) }}
        </p>
        <p class="text-sm" data-test="authorizing-destination">
          {{ t('appAuthorization.destination', { host: client.data.value.redirectsTo }) }}
        </p>
        <p class="text-sm text-secondary">{{ t('appAuthorization.unverified') }}</p>
        <ul class="list-disc space-y-1 pl-5 text-sm text-secondary">
          <li>{{ t('appAuthorization.actsAsYou') }}</li>
          <li>{{ t('appAuthorization.token') }}</li>
          <li>{{ t('appAuthorization.revoke') }}</li>
        </ul>
        <p v-if="decide.isError.value" role="alert" class="text-sm text-danger">
          {{ t('appAuthorization.failed') }}
        </p>
        <div class="flex flex-wrap justify-end gap-2">
          <button
            type="button"
            :class="quietButtonClass"
            :disabled="decide.isPending.value"
            @click="answer(false)"
          >
            {{ t('appAuthorization.deny') }}
          </button>
          <button
            type="button"
            :class="primaryButtonClass"
            :disabled="decide.isPending.value"
            @click="answer(true)"
          >
            {{ t('appAuthorization.allow') }}
          </button>
        </div>
      </template>
    </section>
  </AppPage>
</template>
