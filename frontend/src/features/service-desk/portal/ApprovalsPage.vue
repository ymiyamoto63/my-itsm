<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { RouterLink } from 'vue-router'
import { isStaff, useCurrentUser } from '@/features/platform/auth'
import { DelegationCard } from '@/features/service-desk/approver'
import { useApprovals, useReplyApprovals } from '@/features/service-desk/request'
import { cardClass } from '@/shared/ui/classes'
import EmptyState from '@/shared/ui/EmptyState.vue'
import QueryState from '@/shared/ui/QueryState.vue'
import RequestList from './RequestList.vue'
import AppPage from '@/shared/ui/AppPage.vue'

const { t } = useI18n()
const user = useCurrentUser()
const staff = computed(() => (user.data.value ? isStaff(user.data.value.role) : false))
const approvals = useApprovals()
const replies = useReplyApprovals(staff)
</script>

<template>
  <AppPage :title="t('portal.approvals.title')" :lead="t('portal.approvals.lead')"
    ><DelegationCard v-if="staff" class="mt-6" />
    <QueryState :queries="[approvals]">
      <EmptyState
        v-if="approvals.data.value?.length === 0"
        class="mt-6"
        :message="t('portal.approvals.empty')"
      />
      <div v-else-if="approvals.data.value" :class="[cardClass, 'mt-6 overflow-hidden']">
        <RequestList :requests="approvals.data.value" />
      </div>
    </QueryState>
    <section v-if="staff" class="mt-10" :aria-label="t('portal.approvals.replies')">
      <h2 class="text-lg font-semibold">{{ t('portal.approvals.replies') }}</h2>
      <p class="mt-1 text-sm text-muted">{{ t('portal.approvals.repliesLead') }}</p>
      <QueryState :queries="[replies]">
        <EmptyState
          v-if="replies.data.value?.length === 0"
          class="mt-4"
          :message="t('portal.approvals.repliesEmpty')"
        />
        <ul
          v-else-if="replies.data.value"
          :class="[cardClass, 'mt-4 divide-y divide-line overflow-hidden']"
        >
          <li v-for="held in replies.data.value" :key="held.id">
            <RouterLink
              :to="{ name: 'queue-request', params: { requestKey: held.requestKey } }"
              class="block px-4 py-3 hover:bg-sunken"
            >
              <p class="text-sm">
                <span class="font-mono text-xs text-muted">{{ held.requestKey }}</span>
                <span class="ml-2 font-medium">{{ held.summary }}</span>
              </p>
              <p class="mt-1 text-xs text-muted">
                {{
                  t('portal.approvals.repliedBy', {
                    name: held.author ?? '',
                  })
                }}
              </p>
              <p class="mt-1 line-clamp-2 text-sm break-words whitespace-pre-wrap">
                {{ held.body }}
              </p>
            </RouterLink>
          </li>
        </ul>
      </QueryState>
    </section>
  </AppPage>
</template>
