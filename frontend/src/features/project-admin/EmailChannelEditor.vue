<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRequestTypes } from '@/features/project'
import { HttpError } from '@/shared/api/http'
import { cardClass, inputClass, primaryButtonClass } from '@/shared/ui/classes'
import QueryState from '@/shared/ui/QueryState.vue'
import { useEmailChannel, useSaveEmailChannel, type EmailChannel } from './email-channel-api'

const props = defineProps<{ projectKey: string }>()

const { t } = useI18n()
const channel = useEmailChannel(() => props.projectKey)
const requestTypes = useRequestTypes(() => props.projectKey)
const save = useSaveEmailChannel(() => props.projectKey)

const enabled = ref(false)
const address = ref('')
const requestTypeId = ref('')
const baseline = ref('')

function current(): EmailChannel | null {
  return enabled.value
    ? { address: address.value.trim(), requestTypeId: requestTypeId.value }
    : null
}

watch(
  () => channel.data.value,
  (loaded) => {
    if (loaded === undefined) return
    enabled.value = loaded.channel !== null
    address.value = loaded.channel?.address ?? ''
    requestTypeId.value = loaded.channel?.requestTypeId ?? ''
    baseline.value = JSON.stringify(current())
  },
  { immediate: true },
)

const dirty = computed(() => JSON.stringify(current()) !== baseline.value)
const valid = computed(
  () =>
    !enabled.value ||
    (/^[^@\s]+@[^@\s]+$/.test(address.value.trim()) && requestTypeId.value !== ''),
)
const canSave = computed(() => dirty.value && valid.value && !save.isPending.value)
const domain = computed(() => channel.data.value?.domain ?? null)
const saveError = computed(() => {
  const error = save.error.value
  if (error === null) return null
  return error instanceof HttpError && error.detail !== undefined
    ? error.detail
    : t('common.saveFailed')
})
</script>

<template>
  <QueryState :queries="[channel, requestTypes]">
    <form class="max-w-3xl space-y-6" @submit.prevent="save.mutate(current())">
      <div :class="[cardClass, 'space-y-5 p-5']">
        <p class="text-sm text-slate-500 dark:text-slate-400">{{ t('projectAdmin.email.lead') }}</p>
        <label class="flex items-center gap-2 text-sm font-medium">
          <input v-model="enabled" type="checkbox" class="size-4" />
          {{ t('projectAdmin.email.enabled') }}
        </label>
        <template v-if="enabled">
          <div class="grid gap-4 sm:grid-cols-2">
            <div class="space-y-1.5">
              <label for="email-address" class="block text-sm font-medium">
                {{ t('projectAdmin.email.address') }}
              </label>
              <input
                id="email-address"
                v-model="address"
                type="email"
                autocomplete="off"
                :placeholder="`it@${domain ?? 'support.example.com'}`"
                :class="inputClass"
              />
              <p v-if="domain" class="text-xs text-slate-500 dark:text-slate-400">
                {{ t('projectAdmin.email.domain', { domain }) }}
              </p>
            </div>
            <div class="space-y-1.5">
              <label for="email-request-type" class="block text-sm font-medium">
                {{ t('projectAdmin.email.requestType') }}
              </label>
              <select id="email-request-type" v-model="requestTypeId" :class="inputClass">
                <option value="" disabled>{{ t('projectAdmin.email.pickRequestType') }}</option>
                <option v-for="type in requestTypes.data.value" :key="type.id" :value="type.id">
                  {{ type.name }}
                </option>
              </select>
            </div>
          </div>
          <ul class="list-disc space-y-1 pl-5 text-sm text-slate-500 dark:text-slate-400">
            <li>{{ t('projectAdmin.email.rules.newRequest') }}</li>
            <li>{{ t('projectAdmin.email.rules.reply') }}</li>
            <li>{{ t('projectAdmin.email.rules.ignored') }}</li>
          </ul>
        </template>
      </div>

      <div class="flex flex-wrap items-center gap-3">
        <button type="submit" :class="primaryButtonClass" :disabled="!canSave">
          {{ save.isPending.value ? t('common.saving') : t('common.save') }}
        </button>
        <span v-if="dirty" class="text-sm text-amber-700 dark:text-amber-400">
          {{ t('common.unsaved') }}
        </span>
        <span
          v-else-if="save.isSuccess.value"
          role="status"
          class="text-sm text-emerald-700 dark:text-emerald-400"
        >
          {{ t('projectAdmin.email.saved') }}
        </span>
        <p v-if="saveError" role="alert" class="w-full text-sm text-red-600 dark:text-red-400">
          {{ saveError }}
        </p>
      </div>
    </form>
  </QueryState>
</template>
