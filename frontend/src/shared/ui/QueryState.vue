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
  <div
    v-if="pending"
    role="status"
    :aria-label="t('common.loading')"
    data-test="loading-skeleton"
    class="mt-6 animate-pulse space-y-3"
  >
    <div class="h-4 w-1/3 rounded-md bg-sunken-strong" />
    <div class="h-3 w-full rounded-md bg-sunken" />
    <div class="h-3 w-5/6 rounded-md bg-sunken" />
    <div class="h-3 w-2/3 rounded-md bg-sunken" />
  </div>
  <p v-else-if="failure !== undefined" role="alert" class="mt-6 text-sm text-danger">
    {{ failureMessage }}
  </p>
  <div v-else class="contents"><slot /></div>
</template>
