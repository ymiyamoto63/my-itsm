<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { formatDateTime } from '@/features/request'
import { ServiceAccountLabel, ServiceAccountPicker } from '@/features/service-account'
import CopyField from '@/shared/ui/CopyField.vue'
import QueryState from '@/shared/ui/QueryState.vue'
import { cardClass, inputClass, primaryButtonClass, quietButtonClass } from '@/shared/ui/classes'
import {
  maxIntegrations,
  useCreateIntegration,
  useDeleteIntegration,
  useIntegrations,
  type Integration,
} from './api'

const props = defineProps<{ projectKey: string }>()

const { t } = useI18n()
const integrations = useIntegrations(() => props.projectKey)
const create = useCreateIntegration(() => props.projectKey)
const remove = useDeleteIntegration(() => props.projectKey)

const name = ref('')
const serviceAccountId = ref<string | null>(null)
const created = ref<{ name: string; url: string } | null>(null)
const full = computed(() => (integrations.data.value?.length ?? 0) >= maxIntegrations)
const example = JSON.stringify(
  {
    summary: 'ディスクの空きが 5% 未満',
    details: 'db-01 の /var',
    key: 'disk-db-01',
    priority: 'P2',
  },
  null,
  2,
)

function submit() {
  if (serviceAccountId.value === null) return
  created.value = null
  create.mutate(
    { name: name.value.trim(), serviceAccountId: serviceAccountId.value },
    {
      onSuccess: (result) => {
        created.value = { name: result.integration.name, url: result.url }
        name.value = ''
      },
    },
  )
}

function deleteIntegration(integration: Integration) {
  if (!window.confirm(t('alert.integrations.deleteConfirm', { name: integration.name }))) return
  remove.mutate(integration.id)
}
</script>

<template>
  <section :class="[cardClass, 'mt-10 space-y-5 p-5']" :aria-label="t('alert.integrations.title')">
    <div>
      <h2 class="text-base font-semibold">{{ t('alert.integrations.title') }}</h2>
      <p class="mt-1 text-sm text-slate-500 dark:text-slate-400">
        {{ t('alert.integrations.lead') }}
      </p>
    </div>
    <QueryState :queries="[integrations]">
      <div class="space-y-5">
        <form class="grid gap-3 sm:grid-cols-[1fr_auto] sm:items-end" @submit.prevent="submit">
          <ServiceAccountPicker
            id="alert-integration-service-account"
            v-model="serviceAccountId"
            class="sm:col-span-2"
            :label="t('alert.integrations.serviceAccount')"
            :hint="t('alert.integrations.serviceAccountHint')"
          />
          <div class="space-y-1.5">
            <label for="alert-integration-name" class="block text-sm font-medium">
              {{ t('alert.integrations.name') }}
            </label>
            <input
              id="alert-integration-name"
              v-model="name"
              maxlength="100"
              :placeholder="t('alert.integrations.namePlaceholder')"
              :class="inputClass"
            />
          </div>
          <button
            type="submit"
            :class="primaryButtonClass"
            :disabled="
              name.trim() === '' || serviceAccountId === null || full || create.isPending.value
            "
          >
            {{ t('alert.integrations.create') }}
          </button>
        </form>
        <p v-if="full" class="text-sm text-slate-600 dark:text-slate-300">
          {{ t('alert.integrations.limit', { count: maxIntegrations }) }}
        </p>
        <p v-if="create.error.value" role="alert" class="text-sm text-red-600 dark:text-red-400">
          {{ t('common.saveFailed') }}
        </p>
        <div
          v-if="created"
          role="status"
          class="space-y-2 rounded-lg bg-brand-50 p-3 text-sm dark:bg-brand-500/10"
        >
          <p>{{ t('alert.integrations.created', { name: created.name }) }}</p>
          <CopyField :value="created.url" :label="t('alert.integrations.url')" />
        </div>

        <p
          v-if="integrations.data.value?.length === 0"
          class="text-sm text-slate-500 dark:text-slate-400"
        >
          {{ t('alert.integrations.none') }}
        </p>
        <ul v-else class="divide-y divide-slate-200 dark:divide-slate-700">
          <li
            v-for="integration in integrations.data.value"
            :key="integration.id"
            class="flex flex-wrap items-center justify-between gap-2 py-2"
          >
            <div class="min-w-0">
              <p class="truncate text-sm font-medium">{{ integration.name }}</p>
              <ServiceAccountLabel :service-account-id="integration.serviceAccountId" />
              <p class="text-xs text-slate-500 dark:text-slate-400">
                {{
                  integration.lastReceivedAt === null
                    ? t('alert.integrations.neverReceived')
                    : t('alert.integrations.lastReceivedAt', {
                        date: formatDateTime(integration.lastReceivedAt),
                      })
                }}
              </p>
            </div>
            <button
              type="button"
              :class="quietButtonClass"
              :aria-label="`${t('common.delete')}: ${integration.name}`"
              :disabled="remove.isPending.value"
              @click="deleteIntegration(integration)"
            >
              {{ t('common.delete') }}
            </button>
          </li>
        </ul>

        <div class="space-y-2">
          <h3 class="text-sm font-semibold">{{ t('alert.integrations.howTitle') }}</h3>
          <ul class="list-disc space-y-1 pl-5 text-sm text-slate-500 dark:text-slate-400">
            <li>{{ t('alert.integrations.rules.key') }}</li>
            <li>{{ t('alert.integrations.rules.priority') }}</li>
            <li>{{ t('alert.integrations.rules.resolved') }}</li>
          </ul>
          <pre
            class="overflow-x-auto rounded-lg bg-slate-100 p-3 font-mono text-xs dark:bg-slate-800"
            >{{ example }}</pre>
        </div>
      </div>
    </QueryState>
  </section>
</template>
