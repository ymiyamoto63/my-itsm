<script setup lang="ts">
import { computed } from 'vue'
import { useI18n } from 'vue-i18n'
import { AnnouncementBanner, ServiceStatusSummary } from '@/features/self-service/announcement'
import { useCurrentUser } from '@/features/platform/auth'
import { HelpCenterSearch } from '@/features/self-service/help-center'
import { ServiceMark, useItServices } from '@/features/platform/it-service'
import { useMyRequests } from '@/features/service-desk/request'
import { cardClass } from '@/shared/ui/classes'
import EmptyState from '@/shared/ui/EmptyState.vue'
import QueryState from '@/shared/ui/QueryState.vue'
import { involves } from './my-requests'
import RequestList from './RequestList.vue'
import AppPage from '@/shared/ui/AppPage.vue'

const { t } = useI18n()
const { data: user } = useCurrentUser()
const itServices = useItServices()
const requests = useMyRequests()
const recent = computed(() => {
  const viewer = user.value
  if (viewer === undefined || viewer === null) return []
  return (requests.data.value ?? []).filter((request) => involves(request, viewer.id)).slice(0, 5)
})
</script>

<template>
  <AppPage :heading="t('portal.helpCenter')">
    <AnnouncementBanner :it-service-key="null" class="mb-6" />
    <ServiceStatusSummary class="mb-6" />
    <div
      class="overflow-hidden rounded-2xl bg-primary-deep px-6 pt-8 pb-20 text-on-accent sm:px-10"
      data-test="help-center-hero"
    >
      <h1 class="text-2xl font-bold sm:text-3xl">
        {{ t('portal.greeting', { name: user?.displayName }) }}
      </h1>
      <p class="mt-2 text-on-accent/85">{{ t('portal.lead') }}</p>
    </div>
    <div class="relative -mt-20 px-4 sm:px-8">
      <HelpCenterSearch />
    </div>

    <QueryState :queries="[itServices]">
      <EmptyState
        v-if="itServices.data.value?.length === 0"
        class="mt-6"
        :message="t('portal.noItServices')"
      />
      <ul v-else class="mt-6 grid gap-4 sm:grid-cols-2">
        <li v-for="itService in itServices.data.value" :key="itService.id">
          <RouterLink
            :to="{ name: 'portal-it-service', params: { itServiceKey: itService.key } }"
            :class="[
              cardClass,
              'block h-full p-5 transition hover:border-primary/60 hover:shadow-md focus-visible:outline-2 focus-visible:outline-primary',
            ]"
          >
            <div class="flex items-start gap-3">
              <ServiceMark :look="itService.portal" />
              <div class="min-w-0">
                <p class="font-semibold">{{ itService.name }}</p>
                <p class="mt-1 line-clamp-2 text-sm text-muted">
                  {{ itService.description }}
                </p>
              </div>
            </div>
          </RouterLink>
        </li>
      </ul>
    </QueryState>

    <div v-if="user && recent.length > 0" class="mt-12">
      <div class="flex items-baseline justify-between">
        <h2 class="text-lg font-semibold">{{ t('portal.recentRequests') }}</h2>
        <RouterLink :to="{ name: 'my-requests' }" class="text-sm text-primary hover:underline">
          {{ t('portal.allRequests') }}
        </RouterLink>
      </div>
      <div :class="[cardClass, 'mt-3 overflow-hidden']">
        <RequestList :requests="recent" :viewer-id="user.id" />
      </div>
    </div>
  </AppPage>
</template>
