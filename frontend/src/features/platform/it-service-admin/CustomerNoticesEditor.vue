<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import QueryState from '@/shared/ui/QueryState.vue'
import CustomerNoticeCard from './CustomerNoticeCard.vue'
import { useCustomerNotices } from './customer-notice-api'

const props = defineProps<{ itServiceKey: string }>()

const { t } = useI18n()
const notices = useCustomerNotices(() => props.itServiceKey)
</script>

<template>
  <QueryState :queries="[notices]">
    <div class="max-w-5xl space-y-6">
      <p class="text-sm text-slate-500 dark:text-slate-400">
        {{ t('itServiceAdmin.notices.lead') }}
      </p>
      <CustomerNoticeCard
        v-for="notice in notices.data.value"
        :key="notice.event"
        :it-service-key="itServiceKey"
        :notice="notice"
      />
    </div>
  </QueryState>
</template>
