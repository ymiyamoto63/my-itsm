<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { useMyRequests } from '@/features/request'
import { cardClass, emptyStateClass } from '@/shared/ui/classes'
import QueryState from '@/shared/ui/QueryState.vue'
import RequestList from './RequestList.vue'

const { t } = useI18n()
const requests = useMyRequests()
</script>

<template>
  <section class="mx-auto max-w-5xl px-6 py-10">
    <h1 class="text-2xl font-bold">{{ t('portal.myRequests') }}</h1>
    <p class="mt-1 text-sm text-slate-500 dark:text-slate-400">{{ t('portal.myRequestsLead') }}</p>

    <QueryState :queries="[requests]">
      <p v-if="requests.data.value?.length === 0" :class="emptyStateClass">
        {{ t('portal.noRequests') }}
      </p>
      <div v-else-if="requests.data.value" :class="[cardClass, 'mt-6 overflow-hidden']">
        <RequestList :requests="requests.data.value" />
      </div>
    </QueryState>
  </section>
</template>
