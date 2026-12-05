<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { RouterLink } from 'vue-router'
import { ServiceAssets } from '@/features/configuration/asset'
import { ServiceContracts } from '@/features/configuration/contract'
import { useCurrentUser } from '@/features/platform/auth'
import { useDepartments } from '@/features/platform/department'
import { useSupportDesks } from '@/features/platform/support-desk'
import QueryState from '@/shared/ui/QueryState.vue'
import {
  cardClass,
  emptyStateClass,
  inlineInputClass,
  inputClass,
  quietButtonClass,
} from '@/shared/ui/classes'
import {
  tiers,
  useChangeTier,
  useOpenRequestCounts,
  useServices,
  type ItService,
  type Tier,
} from './api'
import { groupByTier } from './service-groups'
import ServiceOfferingPanel from './ServiceOfferingPanel.vue'
import ServiceOpenRequests from './ServiceOpenRequests.vue'

const { t } = useI18n()
const { data: user } = useCurrentUser()
const services = useServices()
const counts = useOpenRequestCounts()
const expanded = ref<string | null>(null)
const showingAssets = ref<string | null>(null)
const showingContracts = ref<string | null>(null)
const showingOffering = ref<string | null>(null)
const changeTier = useChangeTier()
const query = ref('')
const isAdmin = computed(() => user.value?.role === 'ADMIN')
const departments = useDepartments()
const supportDesks = useSupportDesks()
const ledDesks = computed(() => {
  const led = (departments.data.value ?? [])
    .filter((department) =>
      department.members.some((member) => member.id === user.value?.id && member.role === 'LEAD'),
    )
    .map((department) => department.id)
  return (supportDesks.data.value ?? [])
    .filter((desk) => desk.departmentId !== null && led.includes(desk.departmentId))
    .map((desk) => desk.key)
})

function canManage(service: ItService) {
  return isAdmin.value || ledDesks.value.includes(service.key)
}
const groups = computed(() => groupByTier(services.data.value ?? [], query.value))

function openCount(service: ItService): number {
  return counts.data.value?.[service.id] ?? 0
}

function toggle(service: ItService) {
  expanded.value = expanded.value === service.id ? null : service.id
}

function onTierChange(service: ItService, event: Event) {
  const tier = (event.target as HTMLSelectElement).value as Tier
  changeTier.mutate({ id: service.id, tier })
}
</script>

<template>
  <section class="mx-auto max-w-4xl space-y-4 px-6 py-8">
    <div class="flex flex-wrap items-start justify-between gap-3">
      <div>
        <h1 class="text-xl font-bold">{{ t('serviceCatalog.title') }}</h1>
        <p class="mt-1 text-sm text-slate-500 dark:text-slate-400">
          {{ t('serviceCatalog.lead') }}
        </p>
      </div>
    </div>
    <QueryState :queries="[services]">
      <p v-if="services.data.value?.length === 0" :class="emptyStateClass">
        {{ t('serviceCatalog.empty') }}
      </p>
      <template v-else-if="services.data.value && services.data.value.length > 0">
        <input
          v-model="query"
          type="search"
          :aria-label="t('serviceCatalog.filter')"
          :placeholder="t('serviceCatalog.filterPlaceholder')"
          :class="[inputClass, 'sm:max-w-80']"
        />
        <p v-if="groups.length === 0" :class="emptyStateClass">
          {{ t('serviceCatalog.noMatch', { query: query.trim() }) }}
        </p>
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
              <div class="flex items-start gap-3">
                <div class="min-w-0 flex-1">
                  <h3 class="font-semibold break-words">
                    {{ service.name }}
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
                  <button
                    type="button"
                    :class="[quietButtonClass, 'mt-2 ml-0 px-0']"
                    :aria-expanded="showingAssets === service.id"
                    @click="showingAssets = showingAssets === service.id ? null : service.id"
                  >
                    {{ t('serviceCatalog.assets', { name: service.name }) }}
                  </button>
                  <ServiceAssets
                    v-if="showingAssets === service.id"
                    :service-id="service.id"
                    class="mt-2"
                  />
                  <button
                    type="button"
                    :class="[quietButtonClass, 'mt-2 ml-0 block px-0']"
                    :aria-expanded="showingOffering === service.id"
                    @click="showingOffering = showingOffering === service.id ? null : service.id"
                  >
                    {{ t('serviceCatalog.offeringOf', { name: service.name }) }}
                  </button>
                  <ServiceOfferingPanel
                    v-if="showingOffering === service.id"
                    :service-id="service.id"
                    :service-name="service.name"
                    :editable="canManage(service)"
                    class="mt-2"
                  />
                  <template v-if="isAdmin">
                    <button
                      type="button"
                      :class="[quietButtonClass, 'mt-2 ml-0 block px-0']"
                      :aria-expanded="showingContracts === service.id"
                      @click="
                        showingContracts = showingContracts === service.id ? null : service.id
                      "
                    >
                      {{ t('serviceCatalog.contracts', { name: service.name }) }}
                    </button>
                    <ServiceContracts
                      v-if="showingContracts === service.id"
                      :service-id="service.id"
                      class="mt-2"
                    />
                  </template>
                </div>
                <div class="flex shrink-0 flex-col items-end gap-2">
                  <select
                    v-if="canManage(service)"
                    :value="service.tier"
                    :aria-label="t('serviceCatalog.tierOf', { name: service.name })"
                    :disabled="changeTier.isPending.value"
                    :class="inlineInputClass"
                    @change="(event) => onTierChange(service, event)"
                  >
                    <option v-for="value in tiers" :key="value" :value="value">
                      {{ t(`serviceCatalog.tierShort.${value}`) }}
                    </option>
                  </select>
                  <RouterLink
                    v-if="isAdmin"
                    :to="`/admin/support-desks/${service.key}`"
                    :class="quietButtonClass"
                  >
                    {{ t('serviceCatalog.settings') }}
                  </RouterLink>
                </div>
              </div>
            </li>
          </ul>
        </section>
      </template>
    </QueryState>
  </section>
</template>
