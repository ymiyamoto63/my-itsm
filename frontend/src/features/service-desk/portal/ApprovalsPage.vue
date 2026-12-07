<script setup lang="ts">
import { useI18n } from 'vue-i18n'
import { useApprovals } from '@/features/service-desk/request'
import { cardClass } from '@/shared/ui/classes'
import EmptyState from '@/shared/ui/EmptyState.vue'
import QueryState from '@/shared/ui/QueryState.vue'
import RequestList from './RequestList.vue'
import AppPage from '@/shared/ui/AppPage.vue'

const { t } = useI18n()
const approvals = useApprovals()
</script>

<template>
  <AppPage :title="t('portal.approvals.title')" :lead="t('portal.approvals.lead')"
    ><QueryState :queries="[approvals]">
      <EmptyState
        v-if="approvals.data.value?.length === 0"
        class="mt-6"
        :message="t('portal.approvals.empty')"
      />
      <div v-else-if="approvals.data.value" :class="[cardClass, 'mt-6 overflow-hidden']">
        <RequestList :requests="approvals.data.value" />
      </div>
    </QueryState>
  </AppPage>
</template>
