<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { ServiceAssets } from '@/features/configuration/asset'
import { ServiceContracts } from '@/features/configuration/contract'
import { useCurrentUser } from '@/features/platform/auth'
import { useDepartments } from '@/features/platform/department'
import { useSupportDesks } from '@/features/platform/support-desk'
import { HttpError } from '@/shared/api/http'
import QueryState from '@/shared/ui/QueryState.vue'
import {
  cardClass,
  emptyStateClass,
  inputClass,
  primaryButtonClass,
  quietButtonClass,
} from '@/shared/ui/classes'
import {
  MAX_SERVICES,
  useDeleteService,
  useOpenRequestCounts,
  useSaveService,
  useServices,
  type ItService,
  bodyOf,
  type ServiceBody,
} from './api'
import { groupByTier } from './service-groups'
import ServiceForm from './ServiceForm.vue'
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
const save = useSaveService()
const deletion = useDeleteService()
const editing = ref<string | null>(null)
const adding = ref(false)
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
const choosableDesks = computed(() => (isAdmin.value ? null : ledDesks.value))
const canAdd = computed(() => isAdmin.value || ledDesks.value.length > 0)

function canManage(service: ItService) {
  return (
    isAdmin.value ||
    (service.supportDesk !== null && ledDesks.value.includes(service.supportDesk.key))
  )
}
const full = computed(() => (services.data.value?.length ?? 0) >= MAX_SERVICES)
const groups = computed(() => groupByTier(services.data.value ?? [], query.value))
const saveError = computed(() => {
  const error = save.error.value
  if (error === null) return null
  return error instanceof HttpError && error.status === 409
    ? t('serviceCatalog.nameTaken')
    : t('serviceCatalog.failed')
})

function namesOtherThan(id: string | null): string[] {
  return (services.data.value ?? [])
    .filter((service) => service.id !== id)
    .map((service) => service.name.toLowerCase())
}

function openCount(service: ItService): number {
  return counts.data.value?.[service.id] ?? 0
}

function toggle(service: ItService) {
  expanded.value = expanded.value === service.id ? null : service.id
}

function blank(): ServiceBody {
  return { name: '', description: '', tier: 'TIER_3', supportDesk: null }
}

function startAdding() {
  save.reset()
  editing.value = null
  adding.value = true
}

function startEditing(service: ItService) {
  save.reset()
  adding.value = false
  editing.value = service.id
}

function submit(id: string | null, body: ServiceBody) {
  save.mutate(
    { id, body },
    {
      onSuccess: () => {
        adding.value = false
        editing.value = null
      },
    },
  )
}

function removeService(service: ItService) {
  if (!window.confirm(t('serviceCatalog.deleteConfirm', { name: service.name }))) return
  deletion.mutate(service.id)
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
      <button
        v-if="canAdd && !adding && !full"
        type="button"
        :class="primaryButtonClass"
        @click="startAdding"
      >
        {{ t('serviceCatalog.add') }}
      </button>
    </div>
    <p v-if="canAdd && full" class="text-sm text-slate-500 dark:text-slate-400">
      {{ t('serviceCatalog.full', { count: MAX_SERVICES }) }}
    </p>
    <div v-if="adding" :class="[cardClass, 'p-5']">
      <ServiceForm
        :initial="blank()"
        :support-desk-keys="choosableDesks"
        :taken-names="namesOtherThan(null)"
        :saving="save.isPending.value"
        :error="saveError"
        @save="(body) => submit(null, body)"
        @cancel="adding = false"
      />
    </div>
    <QueryState :queries="[services]">
      <p v-if="services.data.value?.length === 0 && !adding" :class="emptyStateClass">
        {{ isAdmin ? t('serviceCatalog.emptyAdmin') : t('serviceCatalog.empty') }}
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
              <ServiceForm
                v-if="editing === service.id"
                :initial="bodyOf(service)"
                :support-desk-keys="choosableDesks"
                :taken-names="namesOtherThan(service.id)"
                :saving="save.isPending.value"
                :error="saveError"
                @save="(body) => submit(service.id, body)"
                @cancel="editing = null"
              />
              <div v-else class="flex items-start gap-3">
                <div class="min-w-0 flex-1">
                  <h3 class="font-semibold break-words">{{ service.name }}</h3>
                  <p class="mt-0.5 text-xs text-slate-500 dark:text-slate-400">
                    {{
                      service.owners.length > 0
                        ? t('serviceCatalog.ownedBy', {
                            name: service.owners.map((owner) => owner.displayName).join('、'),
                          })
                        : t('serviceCatalog.noOwner')
                    }}
                    ・
                    {{
                      service.supportDesk
                        ? t('serviceCatalog.handledBy', { name: service.supportDesk.name })
                        : t('serviceCatalog.noSupportDesk')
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
                <template v-if="canManage(service)">
                  <button
                    type="button"
                    :class="quietButtonClass"
                    :aria-label="t('serviceCatalog.editLabel', { name: service.name })"
                    @click="startEditing(service)"
                  >
                    {{ t('serviceCatalog.edit') }}
                  </button>
                  <button
                    type="button"
                    :class="quietButtonClass"
                    :disabled="deletion.isPending.value"
                    :aria-label="t('serviceCatalog.deleteLabel', { name: service.name })"
                    @click="removeService(service)"
                  >
                    {{ t('serviceCatalog.delete') }}
                  </button>
                </template>
              </div>
            </li>
          </ul>
        </section>
      </template>
    </QueryState>
  </section>
</template>
