<script setup lang="ts">
import { computed, type Ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { HttpError } from '@/shared/api/http'

interface QueryStatus {
  isPending: Ref<boolean>
  isError: Ref<boolean>
  error: Ref<unknown>
}

const props = defineProps<{ queries: QueryStatus[]; notFound?: string }>()

const { t } = useI18n()
const pending = computed(() => props.queries.some((query) => query.isPending.value))
const failure = computed(() => props.queries.find((query) => query.isError.value)?.error.value)
const failureMessage = computed(() =>
  props.notFound !== undefined && failure.value instanceof HttpError && failure.value.status === 404
    ? props.notFound
    : t('common.loadFailed'),
)
</script>

<template>
  <p v-if="pending" class="mt-6 text-sm text-slate-500">{{ t('common.loading') }}</p>
  <p v-else-if="failure !== undefined" role="alert" class="mt-6 text-sm text-red-600">
    {{ failureMessage }}
  </p>
  <div v-else class="contents"><slot /></div>
</template>
