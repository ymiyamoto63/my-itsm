<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { RouterLink, useRouter } from 'vue-router'
import {
  groupByTier,
  ServiceOpenRequests,
  useOpenRequestCounts,
  useServices,
  type CatalogService,
} from '@/features/configuration/service-catalog'
import { useCurrentUser } from '@/features/platform/auth'
import { type ItService } from '@/features/platform/it-service'
import EmptyState from '@/shared/ui/EmptyState.vue'
import QueryState from '@/shared/ui/QueryState.vue'
import { cardClass, inputClass } from '@/shared/ui/classes'
import CreateItServiceDialog from './CreateItServiceDialog.vue'
import AppPage from '@/shared/ui/AppPage.vue'

const { t } = useI18n()
const router = useRouter()
const currentUser = useCurrentUser()
const services = useServices()
const counts = useOpenRequestCounts()
const expanded = ref<string | null>(null)
const query = ref('')
const groups = computed(() => groupByTier(services.data.value ?? [], query.value))

function openCount(service: CatalogService): number {
  return counts.data.value?.[service.id] ?? 0
}

function toggle(service: CatalogService) {
  expanded.value = expanded.value === service.id ? null : service.id
}

async function openCreated(itService: ItService) {
  await router.push({
    name: 'it-service',
    params: { itServiceKey: itService.key },
    query: { section: 'requestTypes' },
  })
}
</script>

<template>
  <AppPage :title="t('serviceCatalog.title')" :lead="t('serviceCatalog.lead')">
    <template #actions>
      <CreateItServiceDialog
        v-if="currentUser.data.value?.role === 'ADMIN'"
        @created="openCreated"
      />
    </template>
    <div class="mt-6 space-y-4">
      <QueryState :queries="[services]">
        <EmptyState
          v-if="services.data.value?.length === 0"
          class="mt-6"
          :message="t('serviceCatalog.empty')"
        />
        <template v-else-if="services.data.value && services.data.value.length > 0">
          <input
            v-model="query"
            type="search"
            :aria-label="t('serviceCatalog.filter')"
            :placeholder="t('serviceCatalog.filterPlaceholder')"
            :class="[inputClass, 'sm:max-w-80']"
          />
          <EmptyState
            v-if="groups.length === 0"
            class="mt-6"
            :message="t('serviceCatalog.noMatch', { query: query.trim() })"
          />
          <section
            v-for="group in groups"
            :key="group.tier"
            :aria-labelledby="`tier-${group.tier}`"
            class="space-y-2"
          >
            <h2
              :id="`tier-${group.tier}`"
              class="text-sm font-semibold text-slate-500 dark:text-slate-400"
            >
              {{ t(`serviceCatalog.tiers.${group.tier}`) }}
            </h2>
            <ul class="space-y-2">
              <li v-for="service in group.services" :key="service.id" :class="[cardClass, 'p-4']">
                <h3 class="font-semibold break-words">
                  <RouterLink
                    :to="{ name: 'it-service', params: { itServiceKey: service.key } }"
                    class="hover:text-brand-700 hover:underline dark:hover:text-brand-100"
                  >
                    {{ service.name }}
                  </RouterLink>
                  <span class="ml-1 text-xs font-normal text-slate-500 dark:text-slate-400">
                    {{ service.key }}
                  </span>
                </h3>
                <p class="mt-0.5 text-xs text-slate-500 dark:text-slate-400">
                  {{
                    service.owners.length > 0
                      ? t('serviceCatalog.ownedBy', {
                          name: service.owners.map((owner) => owner.displayName).join('、'),
                        })
                      : t('serviceCatalog.noOwner')
                  }}
                </p>
                <p
                  v-if="service.description"
                  class="mt-1 text-sm break-words whitespace-pre-line text-slate-600 dark:text-slate-300"
                >
                  {{ service.description }}
                </p>
                <button
                  v-if="openCount(service) > 0"
                  type="button"
                  class="mt-2 rounded-full bg-amber-100 px-2.5 py-0.5 text-xs font-medium text-amber-900 hover:bg-amber-200 dark:bg-amber-500/15 dark:text-amber-200"
                  :aria-expanded="expanded === service.id"
                  @click="toggle(service)"
                >
                  {{ t('serviceCatalog.openRequests', { count: openCount(service) }) }}
                </button>
                <div
                  v-if="expanded === service.id"
                  class="mt-2"
                  role="region"
                  :aria-label="t('serviceCatalog.openRequestsOf', { name: service.name })"
                >
                  <ServiceOpenRequests :service-id="service.id" />
                </div>
              </li>
            </ul>
          </section>
        </template>
      </QueryState>
    </div>
  </AppPage>
</template>
