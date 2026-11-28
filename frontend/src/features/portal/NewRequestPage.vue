<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRouter } from 'vue-router'
import { useProject, useRequestTypes } from '@/features/project'
import { useSubmitRequest } from '@/features/request'
import { cardClass, primaryButtonClass, secondaryButtonClass } from '@/shared/ui/classes'
import RequestForm from './RequestForm.vue'
import { emptyValues, fieldsOf, missingOf, toAnswers } from './request-form'

const props = defineProps<{ projectKey: string; requestTypeId: string }>()

const { t } = useI18n()
const router = useRouter()
const project = useProject(() => props.projectKey)
const requestTypes = useRequestTypes(() => props.projectKey)
const submit = useSubmitRequest(() => props.projectKey)

const requestType = computed(() =>
  requestTypes.data.value?.find((type) => type.id === props.requestTypeId),
)
const fields = computed(() => (requestType.value ? fieldsOf(requestType.value) : []))
const values = ref(emptyValues())
const attempted = ref(false)
const missing = computed(() =>
  attempted.value ? missingOf(fields.value, values.value) : new Set<string>(),
)

function send() {
  attempted.value = true
  if (missing.value.size > 0) return
  submit.mutate(
    {
      requestTypeId: props.requestTypeId,
      summary: values.value.summary.trim(),
      details: values.value.details.trim(),
      answers: toAnswers(fields.value, values.value),
    },
    {
      onSuccess: (request) => {
        void router.push({
          name: 'request',
          params: { requestKey: request.key },
          state: { submitted: true },
        })
      },
    },
  )
}
</script>

<template>
  <section class="mx-auto max-w-2xl px-6 py-8">
    <RouterLink
      :to="{ name: 'portal-project', params: { projectKey } }"
      class="text-sm text-slate-500 hover:text-slate-700 dark:text-slate-400"
    >
      ← {{ project.data.value?.name ?? t('portal.back') }}
    </RouterLink>

    <p v-if="requestTypes.isPending.value" class="mt-6 text-sm text-slate-500">
      {{ t('common.loading') }}
    </p>
    <p
      v-else-if="requestTypes.isError.value || requestType === undefined"
      role="alert"
      class="mt-6 text-sm text-red-600"
    >
      {{ t('common.loadFailed') }}
    </p>
    <form v-else :class="[cardClass, 'mt-4 p-6 sm:p-8']" novalidate @submit.prevent="send">
      <h1 class="text-xl font-bold">{{ requestType.name }}</h1>
      <p v-if="requestType.description" class="mt-1 text-sm text-slate-500 dark:text-slate-400">
        {{ requestType.description }}
      </p>
      <RequestForm v-model="values" class="mt-6" :fields="fields" :missing="missing" />
      <p v-if="submit.isError.value" role="alert" class="mt-5 text-sm text-red-600">
        {{ t('portal.submitFailed') }}
      </p>
      <div class="mt-8 flex justify-end gap-3">
        <RouterLink
          :to="{ name: 'portal-project', params: { projectKey } }"
          :class="secondaryButtonClass"
        >
          {{ t('common.cancel') }}
        </RouterLink>
        <button type="submit" :class="primaryButtonClass" :disabled="submit.isPending.value">
          {{ submit.isPending.value ? t('portal.submitting') : t('portal.submit') }}
        </button>
      </div>
    </form>
  </section>
</template>
