<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { useApprovals } from '@/features/service-desk/request'
import { cardClass, emptyStateClass } from '@/shared/ui/classes'
import QueryState from '@/shared/ui/QueryState.vue'
import RequestList from './RequestList.vue'

const { t } = useI18n()
const approvals = useApprovals()
</script>

<template>
  <section class="mx-auto max-w-5xl px-6 py-10">
    <h1 class="text-2xl font-bold">{{ t('portal.approvals.title') }}</h1>
    <p class="mt-1 text-sm text-slate-500 dark:text-slate-400">{{ t('portal.approvals.lead') }}</p>

    <QueryState :queries="[approvals]">
      <p v-if="approvals.data.value?.length === 0" :class="emptyStateClass">
        {{ t('portal.approvals.empty') }}
      </p>
      <div v-else-if="approvals.data.value" :class="[cardClass, 'mt-6 overflow-hidden']">
        <RequestList :requests="approvals.data.value" />
      </div>
    </QueryState>
  </section>
</template>
