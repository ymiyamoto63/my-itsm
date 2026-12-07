<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { formatDateTime } from '@/features/service-desk/request'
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
import { confirmAction } from '@/shared/ui/confirm'
import { notify } from '@/shared/ui/toast'

const props = defineProps<{ itServiceKey: string }>()

const { t } = useI18n()
const integrations = useIntegrations(() => props.itServiceKey)
const create = useCreateIntegration(() => props.itServiceKey)
const remove = useDeleteIntegration(() => props.itServiceKey)

const name = ref('')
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
  created.value = null
  create.mutate(
    { name: name.value.trim() },
    {
      onSuccess: (result) => {
        created.value = { name: result.integration.name, url: result.url }
        name.value = ''
      },
    },
  )
}

async function deleteIntegration(integration: Integration) {
  const confirmed = await confirmAction({
    message: t('alert.integrations.deleteConfirm', { name: integration.name }),
    action: t('common.delete'),
    destructive: true,
  })
  if (!confirmed) return
  remove.mutate(integration.id, {
    onSuccess: () => {
      notify(t('common.deleted', { name: integration.name }))
    },
  })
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
            :disabled="name.trim() === '' || full || create.isPending.value"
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
        <p v-if="remove.isError.value" role="alert" class="text-sm text-red-600 dark:text-red-400">
          {{ t('common.deleteFailed') }}
        </p>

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
