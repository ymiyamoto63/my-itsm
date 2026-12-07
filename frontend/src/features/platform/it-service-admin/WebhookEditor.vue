<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRequestTypes } from '@/features/platform/it-service'
import { formatDateTime } from '@/features/service-desk/request'
import CopyField from '@/shared/ui/CopyField.vue'
import QueryState from '@/shared/ui/QueryState.vue'
import { cardClass, inputClass, primaryButtonClass, quietButtonClass } from '@/shared/ui/classes'
import {
  maxWebhooks,
  useCreateWebhook,
  useDeleteWebhook,
  useWebhooks,
  type Webhook,
} from './webhook-api'
import { confirmAction } from '@/shared/ui/confirm'
import { notify } from '@/shared/ui/toast'

const props = defineProps<{ itServiceKey: string }>()

const { t } = useI18n()
const webhooks = useWebhooks(() => props.itServiceKey)
const requestTypes = useRequestTypes(() => props.itServiceKey)
const create = useCreateWebhook(() => props.itServiceKey)
const remove = useDeleteWebhook(() => props.itServiceKey)

const name = ref('')
const requestTypeId = ref('')
const created = ref<{ name: string; url: string } | null>(null)
const full = computed(() => (webhooks.data.value?.length ?? 0) >= maxWebhooks)
const example = computed(() =>
  JSON.stringify(
    { summary: 'ディスクの空きが 5% 未満', details: 'db-01 の /var', key: 'disk-db-01' },
    null,
    2,
  ),
)

function typeName(webhook: Webhook) {
  return requestTypes.data.value?.find((type) => type.id === webhook.requestTypeId)?.name ?? ''
}

function submit() {
  created.value = null
  create.mutate(
    { name: name.value.trim(), requestTypeId: requestTypeId.value },
    {
      onSuccess: (result) => {
        created.value = { name: result.webhook.name, url: result.url }
        name.value = ''
      },
    },
  )
}

async function deleteWebhook(webhook: Webhook) {
  const confirmed = await confirmAction({
    message: t('itServiceAdmin.webhooks.deleteConfirm', { name: webhook.name }),
    action: t('common.delete'),
    destructive: true,
  })
  if (!confirmed) return
  remove.mutate(webhook.id, {
    onSuccess: () => {
      notify(t('common.deleted', { name: webhook.name }))
    },
  })
}
</script>

<template>
  <QueryState :queries="[webhooks, requestTypes]">
    <div class="max-w-3xl space-y-6">
      <div :class="[cardClass, 'space-y-4 p-5']">
        <p class="text-sm text-slate-500 dark:text-slate-400">
          {{ t('itServiceAdmin.webhooks.lead') }}
        </p>
        <form class="grid gap-3 sm:grid-cols-[1fr_1fr_auto] sm:items-end" @submit.prevent="submit">
          <div class="space-y-1.5">
            <label for="webhook-name" class="block text-sm font-medium">
              {{ t('itServiceAdmin.webhooks.name') }}
            </label>
            <input
              id="webhook-name"
              v-model="name"
              maxlength="100"
              :placeholder="t('itServiceAdmin.webhooks.namePlaceholder')"
              :class="inputClass"
            />
          </div>
          <div class="space-y-1.5">
            <label for="webhook-request-type" class="block text-sm font-medium">
              {{ t('itServiceAdmin.webhooks.requestType') }}
            </label>
            <select id="webhook-request-type" v-model="requestTypeId" :class="inputClass">
              <option value="" disabled>{{ t('itServiceAdmin.email.pickRequestType') }}</option>
              <option v-for="type in requestTypes.data.value" :key="type.id" :value="type.id">
                {{ type.name }}
              </option>
            </select>
          </div>
          <button
            type="submit"
            :class="primaryButtonClass"
            :disabled="name.trim() === '' || requestTypeId === '' || full || create.isPending.value"
          >
            {{ t('itServiceAdmin.webhooks.create') }}
          </button>
        </form>
        <p v-if="full" class="text-sm text-slate-600 dark:text-slate-300">
          {{ t('itServiceAdmin.webhooks.limit', { count: maxWebhooks }) }}
        </p>
        <p v-if="create.error.value" role="alert" class="text-sm text-red-600 dark:text-red-400">
          {{ t('common.saveFailed') }}
        </p>
        <div
          v-if="created"
          role="status"
          class="space-y-2 rounded-lg bg-brand-50 p-3 text-sm dark:bg-brand-500/10"
        >
          <p>{{ t('itServiceAdmin.webhooks.created', { name: created.name }) }}</p>
          <CopyField :value="created.url" :label="t('itServiceAdmin.webhooks.url')" />
        </div>
      </div>

      <div :class="[cardClass, 'space-y-3 p-5']">
        <h2 class="text-sm font-semibold">{{ t('itServiceAdmin.webhooks.howTitle') }}</h2>
        <ul class="list-disc space-y-1 pl-5 text-sm text-slate-500 dark:text-slate-400">
          <li>{{ t('itServiceAdmin.webhooks.rules.request') }}</li>
          <li>{{ t('itServiceAdmin.webhooks.rules.key') }}</li>
          <li>{{ t('itServiceAdmin.webhooks.rules.reporter') }}</li>
        </ul>
        <pre
          class="overflow-x-auto rounded-lg bg-slate-100 p-3 font-mono text-xs dark:bg-slate-800"
          >{{ example }}</pre>
      </div>

      <div :class="[cardClass, 'p-5']">
        <p
          v-if="webhooks.data.value?.length === 0"
          class="text-sm text-slate-500 dark:text-slate-400"
        >
          {{ t('itServiceAdmin.webhooks.none') }}
        </p>
        <ul v-else class="divide-y divide-slate-200 dark:divide-slate-700">
          <li
            v-for="webhook in webhooks.data.value"
            :key="webhook.id"
            class="flex flex-wrap items-center justify-between gap-2 py-2"
          >
            <div class="min-w-0">
              <p class="truncate text-sm font-medium">{{ webhook.name }}</p>
              <p class="text-xs text-slate-500 dark:text-slate-400">
                {{ typeName(webhook) }}
                ·
                {{
                  webhook.lastReceivedAt === null
                    ? t('itServiceAdmin.webhooks.neverReceived')
                    : t('itServiceAdmin.webhooks.lastReceivedAt', {
                        date: formatDateTime(webhook.lastReceivedAt),
                      })
                }}
              </p>
            </div>
            <button
              type="button"
              :class="quietButtonClass"
              :aria-label="`${t('common.delete')}: ${webhook.name}`"
              :disabled="remove.isPending.value"
              @click="deleteWebhook(webhook)"
            >
              {{ t('common.delete') }}
            </button>
          </li>
        </ul>
        <p v-if="remove.isError.value" role="alert" class="text-sm text-red-600 dark:text-red-400">
          {{ t('common.deleteFailed') }}
        </p>
      </div>
    </div>
  </QueryState>
</template>
