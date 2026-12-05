<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRouter } from 'vue-router'
import {
  emptyValues,
  fieldsOf,
  missingOf,
  RequestForm,
  toAnswers,
} from '@/features/service-desk/portal'
import { useSupportDesks, useRequestTypes } from '@/features/platform/support-desk'
import { cardClass, inputClass, primaryButtonClass, quietButtonClass } from '@/shared/ui/classes'
import { useCustomers, useRaiseOnBehalf, type Customer } from './api'

const { t } = useI18n()
const router = useRouter()
const supportDesks = useSupportDesks()
const supportDeskKey = ref('')
const requestTypes = useRequestTypes(supportDeskKey)
const requestTypeId = ref('')
const search = ref('')
const customers = useCustomers(search)
const customer = ref<Customer | null>(null)
const values = ref(emptyValues())
const attempted = ref(false)
const raise = useRaiseOnBehalf(supportDeskKey)

watch(supportDeskKey, () => {
  requestTypeId.value = ''
})
watch(requestTypeId, () => {
  values.value = emptyValues()
  attempted.value = false
})

const requestType = computed(() =>
  requestTypes.data.value?.find((type) => type.id === requestTypeId.value),
)
const fields = computed(() => (requestType.value ? fieldsOf(requestType.value) : []))
const missing = computed(() =>
  attempted.value ? missingOf(fields.value, values.value) : new Set<string>(),
)

function send() {
  attempted.value = true
  const chosen = customer.value
  if (chosen === null || missing.value.size > 0) return
  raise.mutate(
    {
      customerId: chosen.id,
      requestTypeId: requestTypeId.value,
      summary: values.value.summary.trim(),
      details: values.value.details.trim(),
      answers: toAnswers(fields.value, values.value),
    },
    {
      onSuccess: (created) => {
        void router.push({ name: 'queue-request', params: { requestKey: created.key } })
      },
    },
  )
}
</script>

<template>
  <section class="mx-auto max-w-3xl px-6 py-8">
    <h1 class="text-2xl font-bold">{{ t('onBehalf.title') }}</h1>
    <p class="mt-1 text-sm text-slate-500 dark:text-slate-400">{{ t('onBehalf.lead') }}</p>

    <form :class="[cardClass, 'mt-6 space-y-5 p-6']" novalidate @submit.prevent="send">
      <div class="grid gap-4 sm:grid-cols-2">
        <label class="block text-sm">
          <span class="font-medium">{{ t('onBehalf.supportDesk') }}</span>
          <select v-model="supportDeskKey" :class="[inputClass, 'mt-1']">
            <option value="" disabled>{{ t('onBehalf.choose') }}</option>
            <option
              v-for="supportDesk in supportDesks.data.value"
              :key="supportDesk.key"
              :value="supportDesk.key"
            >
              {{ supportDesk.name }}
            </option>
          </select>
        </label>
        <label class="block text-sm">
          <span class="font-medium">{{ t('onBehalf.requestType') }}</span>
          <select
            v-model="requestTypeId"
            :class="[inputClass, 'mt-1']"
            :disabled="supportDeskKey === ''"
          >
            <option value="" disabled>{{ t('onBehalf.choose') }}</option>
            <option v-for="type in requestTypes.data.value" :key="type.id" :value="type.id">
              {{ type.name }}
            </option>
          </select>
        </label>
      </div>

      <fieldset class="space-y-2">
        <legend class="text-sm font-medium">{{ t('onBehalf.customer') }}</legend>
        <div v-if="customer" class="flex items-center gap-2 text-sm">
          <span>{{
            t('onBehalf.chosen', { name: `${customer.displayName} <${customer.email}>` })
          }}</span>
          <button type="button" :class="quietButtonClass" @click="customer = null">
            {{ t('onBehalf.change') }}
          </button>
        </div>
        <template v-else>
          <input
            v-model="search"
            type="search"
            :aria-label="t('onBehalf.customerSearch')"
            :placeholder="t('onBehalf.customerSearch')"
            :class="[inputClass, attempted ? 'border-red-500' : '']"
          />
          <p
            v-if="customers.data.value?.length === 0"
            class="text-sm text-slate-500 dark:text-slate-400"
          >
            {{ t('onBehalf.noCustomers') }}
          </p>
          <ul class="space-y-1">
            <li v-for="found in customers.data.value" :key="found.id">
              <button
                type="button"
                class="w-full rounded-lg px-3 py-2 text-left text-sm hover:bg-slate-100 dark:hover:bg-slate-800"
                @click="customer = found"
              >
                <span class="font-medium">{{ found.displayName }}</span>
                <span class="ml-2 text-slate-500 dark:text-slate-400">{{ found.email }}</span>
              </button>
            </li>
          </ul>
        </template>
      </fieldset>

      <RequestForm v-if="requestType" v-model="values" :fields="fields" :missing="missing" />

      <p v-if="raise.isError.value" role="alert" class="text-sm text-red-600">
        {{ t('onBehalf.failed') }}
      </p>
      <div class="flex justify-end">
        <button
          type="submit"
          :class="primaryButtonClass"
          :disabled="raise.isPending.value || requestType === undefined"
        >
          {{ raise.isPending.value ? t('onBehalf.submitting') : t('onBehalf.submit') }}
        </button>
      </div>
    </form>
  </section>
</template>
