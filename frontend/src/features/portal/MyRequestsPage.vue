<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { useCurrentUser } from '@/features/auth'
import { useMyRequests } from '@/features/request'
import { cardClass, emptyStateClass } from '@/shared/ui/classes'
import QueryState from '@/shared/ui/QueryState.vue'
import RequestList from './RequestList.vue'

const scopes = ['ALL', 'MINE', 'SHARED'] as const
type Scope = (typeof scopes)[number]

const { t } = useI18n()
const requests = useMyRequests()
const { data: user } = useCurrentUser()
const scope = ref<Scope>('ALL')

const anyShared = computed(() =>
  (requests.data.value ?? []).some((request) => request.reporter.id !== user.value?.id),
)
const shown = computed(() =>
  (requests.data.value ?? []).filter((request) => {
    const mine = request.reporter.id === user.value?.id
    return scope.value === 'ALL' || (scope.value === 'MINE') === mine
  }),
)
</script>

<template>
  <section class="mx-auto max-w-5xl px-6 py-10">
    <h1 class="text-2xl font-bold">{{ t('portal.myRequests') }}</h1>
    <p class="mt-1 text-sm text-slate-500 dark:text-slate-400">{{ t('portal.myRequestsLead') }}</p>

    <QueryState :queries="[requests]">
      <p v-if="requests.data.value?.length === 0" :class="emptyStateClass">
        {{ t('portal.noRequests') }}
      </p>
      <template v-else>
        <div
          v-if="anyShared"
          role="radiogroup"
          :aria-label="t('portal.scope.label')"
          class="mt-6 inline-flex rounded-lg border border-slate-200 p-0.5 text-sm dark:border-slate-800"
        >
          <button
            v-for="option in scopes"
            :key="option"
            type="button"
            role="radio"
            :aria-checked="scope === option"
            class="rounded-md px-3 py-1 transition"
            :class="
              scope === option
                ? 'bg-slate-100 font-medium dark:bg-slate-800'
                : 'text-slate-600 hover:bg-slate-50 dark:text-slate-300 dark:hover:bg-slate-800/50'
            "
            @click="scope = option"
          >
            {{ t(`portal.scope.${option}`) }}
          </button>
        </div>
        <p v-if="shown.length === 0" :class="emptyStateClass">
          {{ t(`portal.scopeEmpty.${scope}`) }}
        </p>
        <div v-else :class="[cardClass, 'mt-4 overflow-hidden']">
          <RequestList :requests="shown" />
        </div>
      </template>
    </QueryState>
  </section>
</template>
