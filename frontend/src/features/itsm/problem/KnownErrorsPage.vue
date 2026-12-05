<script setup lang="ts">
import { ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { StatusBadge } from '@/features/service-desk/request'
import QueryState from '@/shared/ui/QueryState.vue'
import { cardClass, emptyStateClass, inputClass } from '@/shared/ui/classes'
import { useDebounced } from '@/shared/ui/debounced'
import { useKnownErrors } from './api'

const { t } = useI18n()
const search = ref('')
const debounced = useDebounced(search)
const knownErrors = useKnownErrors(() => debounced.value.trim())
</script>

<template>
  <section class="mx-auto max-w-4xl space-y-4 px-6 py-8">
    <div>
      <h1 class="text-xl font-bold">{{ t('problem.knownErrors.title') }}</h1>
      <p class="mt-1 text-sm text-slate-500 dark:text-slate-400">
        {{ t('problem.knownErrors.lead') }}
      </p>
    </div>
    <input
      v-model="search"
      type="search"
      maxlength="200"
      :aria-label="t('problem.knownErrors.search')"
      :placeholder="t('problem.knownErrors.search')"
      :class="inputClass"
    />
    <QueryState :queries="[knownErrors]">
      <p v-if="knownErrors.data.value?.length === 0" :class="emptyStateClass">
        {{ t('problem.knownErrors.empty') }}
      </p>
      <ul v-else class="space-y-3">
        <li
          v-for="knownError in knownErrors.data.value"
          :key="knownError.key"
          :class="[cardClass, 'space-y-3 p-5']"
        >
          <div class="flex flex-wrap items-start justify-between gap-2">
            <RouterLink :to="`/queue/${knownError.key}`" class="min-w-0 hover:underline">
              <span class="font-mono text-xs text-slate-500">{{ knownError.key }}</span>
              <span class="block font-semibold break-words">{{ knownError.summary }}</span>
            </RouterLink>
            <StatusBadge :status="knownError.status" />
          </div>
          <dl class="grid gap-3 text-sm sm:grid-cols-2">
            <div>
              <dt class="text-xs font-medium text-slate-500">
                {{ t('problem.record.workaround') }}
              </dt>
              <dd class="break-words whitespace-pre-line">{{ knownError.workaround }}</dd>
            </div>
            <div v-if="knownError.rootCause !== ''">
              <dt class="text-xs font-medium text-slate-500">
                {{ t('problem.record.rootCause') }}
              </dt>
              <dd class="break-words whitespace-pre-line">{{ knownError.rootCause }}</dd>
            </div>
          </dl>
          <p class="flex flex-wrap items-center gap-2 text-sm">
            <span class="text-xs font-medium text-slate-500">
              {{ t('problem.knownErrors.fixChange') }}
            </span>
            <template v-if="knownError.fixChange">
              <RouterLink
                :to="`/queue/${knownError.fixChange.key}`"
                class="min-w-0 break-words text-brand-600 hover:underline"
              >
                {{ knownError.fixChange.key }} {{ knownError.fixChange.summary }}
              </RouterLink>
              <StatusBadge :status="knownError.fixChange.status" />
            </template>
            <span v-else class="text-slate-500">{{ t('problem.knownErrors.noFixChange') }}</span>
          </p>
        </li>
      </ul>
    </QueryState>
  </section>
</template>
