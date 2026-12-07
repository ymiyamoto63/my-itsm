<script setup lang="ts">
import { ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { StatusBadge } from '@/features/service-desk/request'
import EmptyState from '@/shared/ui/EmptyState.vue'
import QueryState from '@/shared/ui/QueryState.vue'
import { cardClass, inputClass } from '@/shared/ui/classes'
import { useDebounced } from '@/shared/ui/debounced'
import { useKnownErrors } from './api'

const { t } = useI18n()
const search = ref('')
const debounced = useDebounced(search)
const knownErrors = useKnownErrors(() => debounced.value.trim())
import AppPage from '@/shared/ui/AppPage.vue'
</script>

<template>
  <AppPage :title="t('problem.knownErrors.title')" :lead="t('problem.knownErrors.lead')">
    <div class="mt-6 space-y-4">
      <input
        v-model="search"
        type="search"
        maxlength="200"
        :aria-label="t('problem.knownErrors.search')"
        :placeholder="t('problem.knownErrors.search')"
        :class="inputClass"
      />
      <QueryState :queries="[knownErrors]">
        <EmptyState
          v-if="knownErrors.data.value?.length === 0"
          class="mt-6"
          :message="t('problem.knownErrors.empty')"
        />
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
    </div>
  </AppPage>
</template>
