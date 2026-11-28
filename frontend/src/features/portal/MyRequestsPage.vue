<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { useMyRequests } from '@/features/request'
import { cardClass } from '@/shared/ui/classes'
import RequestList from './RequestList.vue'

const { t } = useI18n()
const requests = useMyRequests()
</script>

<template>
  <section class="mx-auto max-w-5xl px-6 py-10">
    <h1 class="text-2xl font-bold">{{ t('portal.myRequests') }}</h1>
    <p class="mt-1 text-sm text-slate-500 dark:text-slate-400">{{ t('portal.myRequestsLead') }}</p>

    <p v-if="requests.isPending.value" class="mt-8 text-sm text-slate-500">
      {{ t('common.loading') }}
    </p>
    <p v-else-if="requests.isError.value" role="alert" class="mt-8 text-sm text-red-600">
      {{ t('common.loadFailed') }}
    </p>
    <p
      v-else-if="requests.data.value?.length === 0"
      class="mt-8 rounded-2xl border border-dashed border-slate-300 p-10 text-center text-sm text-slate-500 dark:border-slate-700"
    >
      {{ t('portal.noRequests') }}
    </p>
    <div v-else-if="requests.data.value" :class="[cardClass, 'mt-6 overflow-hidden']">
      <RequestList :requests="requests.data.value" />
    </div>
  </section>
</template>
