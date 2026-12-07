<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRoute, useRouter } from 'vue-router'
import {
  cardClass,
  emptyStateClass,
  inputClass,
  primaryButtonClass,
  secondaryButtonClass,
} from '@/shared/ui/classes'
import QueryState from '@/shared/ui/QueryState.vue'
import { ServiceAssets } from '@/features/configuration/asset'
import {
  ServiceOfferingPanel,
  ServiceOpenRequests,
  tiers,
  useChangeTier,
  useServices,
  type Tier,
} from '@/features/configuration/service-catalog'
import { useCurrentUser } from '@/features/platform/auth'
import { useDepartments } from '@/features/platform/department'
import {
  useItService,
  useRequestTypes,
  useUpdateItService,
  type RequestType,
} from '@/features/platform/it-service'
import { StaffFieldEditor } from '@/features/service-desk/staff-field'
import DepartmentSelect from './DepartmentSelect.vue'
import AutomationRules from './AutomationRules.vue'
import CustomerNoticesEditor from './CustomerNoticesEditor.vue'
import EmailChannelEditor from './EmailChannelEditor.vue'
import PortalLookEditor from './PortalLookEditor.vue'
import RequestTypeEditor from './RequestTypeEditor.vue'
import { RequestTypeOption, ServiceContracts } from '@/features/configuration/contract'
import { TaskTemplatesEditor } from '@/features/service-desk/task'
import PlanSlaEditor from './PlanSlaEditor.vue'
import { usePlanSlas } from './plan-sla-api'
import { planOf, requestTypeOf, type SlaScope } from './sla-scope'
import SlaMetricsEditor from './SlaMetricsEditor.vue'
import SlaScopePicker from './SlaScopePicker.vue'
import TypeSlaEditor from './TypeSlaEditor.vue'
import WebhookEditor from './WebhookEditor.vue'
import WorkflowEditor from './WorkflowEditor.vue'

const props = defineProps<{ itServiceKey: string }>()

const { t } = useI18n()
const route = useRoute()
const currentUser = useCurrentUser()
const router = useRouter()
const itService = useItService(() => props.itServiceKey)
const requestTypes = useRequestTypes(() => props.itServiceKey)
const groups = computed(() => [
  ...new Set(
    (requestTypes.data.value ?? []).map((type) => type.group).filter((group) => group !== ''),
  ),
])
const updateItService = useUpdateItService(() => props.itServiceKey)
const slaScope = ref<SlaScope>('')
watch(
  () => props.itServiceKey,
  () => {
    slaScope.value = ''
  },
)
const planSlas = usePlanSlas(() => props.itServiceKey)
const scopedPlan = computed(() =>
  (planSlas.data.value ?? []).find((plan) => plan.planId === planOf(slaScope.value)),
)
const scopedType = computed(() => requestTypeOf(slaScope.value))

const catalog = useServices()
const entry = computed(() =>
  (catalog.data.value ?? []).find((service) => service.key === props.itServiceKey),
)
const changeTier = useChangeTier()
const departments = useDepartments()
const departmentName = computed(
  () =>
    (departments.data.value ?? []).find(
      (department) => department.id === itService.data.value?.departmentId,
    )?.name,
)
const isAdmin = computed(() => currentUser.data.value?.role === 'ADMIN')
const manageable = computed(() => itService.data.value?.manageable === true)

function onTierChange(event: Event) {
  if (entry.value === undefined) return
  changeTier.mutate({
    id: entry.value.id,
    tier: (event.target as HTMLSelectElement).value as Tier,
  })
}

const viewSections = ['overview', 'offering', 'contracts', 'assets'] as const
const settingSections = [
  'requestTypes',
  'workflow',
  'staffFields',
  'sla',
  'portal',
  'email',
  'webhooks',
  'notices',
  'automation',
] as const
type Section = (typeof viewSections)[number] | (typeof settingSections)[number]
const sections = computed<Section[]>(() => [
  ...viewSections.filter((item) => item !== 'contracts' || isAdmin.value),
  ...(manageable.value ? settingSections : []),
])
const section = computed<Section>(
  () => sections.value.find((candidate) => candidate === route.query.section) ?? 'overview',
)

const NEW = 'new'
const selectedId = computed(() =>
  typeof route.query.type === 'string' ? route.query.type : undefined,
)
const selected = computed<RequestType | null | undefined>(() => {
  if (selectedId.value === NEW) return null
  return requestTypes.data.value?.find((type) => type.id === selectedId.value)
})

async function select(id: string | undefined) {
  await router.replace({
    query: id === undefined ? { section: 'requestTypes' } : { section: 'requestTypes', type: id },
  })
}

const settingsOpen = ref(false)
const name = ref('')
const description = ref('')
const departmentId = ref('')
watch(
  () => itService.data.value,
  (current) => {
    name.value = current?.name ?? ''
    description.value = current?.description ?? ''
    departmentId.value = current?.departmentId ?? ''
  },
  { immediate: true },
)

function saveSettings() {
  updateItService.mutate(
    {
      name: name.value.trim(),
      description: description.value.trim(),
      departmentId: departmentId.value,
    },
    {
      onSuccess: () => {
        settingsOpen.value = false
      },
    },
  )
}
</script>

<template>
  <section class="mx-auto max-w-7xl px-6 py-8">
    <RouterLink
      :to="{ name: 'services' }"
      class="text-sm text-slate-500 hover:text-slate-700 dark:text-slate-400"
    >
      ← {{ t('serviceCatalog.title') }}
    </RouterLink>

    <QueryState :queries="[itService]" :not-found="t('itServiceAdmin.notFound')">
      <template v-if="itService.data.value">
        <header class="mt-3 flex flex-wrap items-start justify-between gap-4">
          <div>
            <div class="flex items-center gap-2">
              <span
                class="rounded-md bg-brand-50 px-1.5 py-0.5 font-mono text-xs font-semibold text-brand-700 dark:bg-brand-500/15 dark:text-brand-100"
              >
                {{ itService.data.value.key }}
              </span>
              <h1 class="text-2xl font-bold">{{ itService.data.value.name }}</h1>
            </div>
            <p class="mt-1 text-sm text-slate-500 dark:text-slate-400">
              {{ itService.data.value.description }}
            </p>
          </div>
          <button
            v-if="manageable"
            type="button"
            :class="secondaryButtonClass"
            @click="settingsOpen = !settingsOpen"
          >
            {{ t('itServiceAdmin.edit') }}
          </button>
        </header>

        <form
          v-if="settingsOpen && manageable"
          :class="[cardClass, 'mt-4 grid gap-4 p-5 sm:grid-cols-[1fr_2fr_1fr_auto] sm:items-end']"
          @submit.prevent="saveSettings"
        >
          <div class="space-y-1.5">
            <label for="settings-name" class="block text-sm font-medium">
              {{ t('itServiceAdmin.name') }}
            </label>
            <input id="settings-name" v-model="name" :class="inputClass" />
          </div>
          <div class="space-y-1.5">
            <label for="settings-description" class="block text-sm font-medium">
              {{ t('itServiceAdmin.description') }}
            </label>
            <input id="settings-description" v-model="description" :class="inputClass" />
          </div>
          <DepartmentSelect
            id="settings-department"
            v-model="departmentId"
            :disabled="currentUser.data.value?.role !== 'ADMIN'"
          />
          <button
            type="submit"
            :class="primaryButtonClass"
            :disabled="name.trim() === '' || departmentId === '' || updateItService.isPending.value"
          >
            {{ t('common.save') }}
          </button>
          <p
            v-if="updateItService.isError.value"
            role="alert"
            class="text-sm text-red-600 dark:text-red-400"
          >
            {{ t('common.saveFailed') }}
          </p>
        </form>

        <nav
          :aria-label="t('itServiceAdmin.settings')"
          class="mt-8 flex flex-wrap gap-x-1 border-b border-slate-200 dark:border-slate-800"
        >
          <RouterLink
            v-for="item in sections"
            :key="item"
            :to="{ query: item === 'overview' ? {} : { section: item } }"
            :aria-current="section === item ? 'page' : undefined"
            class="-mb-px border-b-2 px-3 py-2 text-sm font-medium whitespace-nowrap transition"
            :class="
              section === item
                ? 'border-brand-600 text-brand-700 dark:text-brand-100'
                : 'border-transparent text-slate-500 hover:text-slate-700 dark:text-slate-400'
            "
          >
            {{ t(`itServiceAdmin.sections.${item}`) }}
          </RouterLink>
        </nav>

        <div v-if="section === 'overview'" class="mt-6 space-y-6">
          <dl class="grid gap-4 sm:grid-cols-3">
            <div>
              <dt class="text-xs font-medium text-slate-500 dark:text-slate-400">
                {{ t('itServiceAdmin.department') }}
              </dt>
              <dd class="mt-1 text-sm">{{ departmentName ?? '—' }}</dd>
            </div>
            <div v-if="entry">
              <dt class="text-xs font-medium text-slate-500 dark:text-slate-400">
                {{ t('itServiceAdmin.owners') }}
              </dt>
              <dd class="mt-1 text-sm">
                {{
                  entry.owners.length > 0
                    ? entry.owners.map((owner) => owner.displayName).join('、')
                    : t('serviceCatalog.noOwner')
                }}
              </dd>
            </div>
            <div v-if="entry">
              <dt class="text-xs font-medium text-slate-500 dark:text-slate-400">
                <label for="service-tier">{{ t('itServiceAdmin.tier') }}</label>
              </dt>
              <dd class="mt-1 text-sm">
                <select
                  v-if="manageable"
                  id="service-tier"
                  :value="entry.tier"
                  :disabled="changeTier.isPending.value"
                  :class="inputClass"
                  @change="onTierChange"
                >
                  <option v-for="value in tiers" :key="value" :value="value">
                    {{ t(`serviceCatalog.tiers.${value}`) }}
                  </option>
                </select>
                <template v-else>{{ t(`serviceCatalog.tiers.${entry.tier}`) }}</template>
                <p
                  v-if="changeTier.isError.value"
                  role="alert"
                  class="mt-1 text-sm text-red-600 dark:text-red-400"
                >
                  {{ t('common.saveFailed') }}
                </p>
              </dd>
            </div>
          </dl>
          <section :aria-label="t('itServiceAdmin.openRequests')">
            <h2 class="text-sm font-semibold">{{ t('itServiceAdmin.openRequests') }}</h2>
            <ServiceOpenRequests :service-id="itService.data.value.id" class="mt-2" />
          </section>
        </div>

        <div v-else-if="section === 'offering'" class="mt-6">
          <ServiceOfferingPanel
            :service-id="itService.data.value.id"
            :service-name="itService.data.value.name"
            :editable="manageable"
          />
        </div>

        <div v-else-if="section === 'contracts'" class="mt-6">
          <ServiceContracts :service-id="itService.data.value.id" />
        </div>

        <div v-else-if="section === 'assets'" class="mt-6">
          <ServiceAssets :service-id="itService.data.value.id" />
        </div>

        <div v-else-if="section === 'workflow'" class="mt-6">
          <WorkflowEditor :it-service-key="itService.data.value.key" />
        </div>

        <div v-else-if="section === 'staffFields'" class="mt-6">
          <StaffFieldEditor :it-service-key="itService.data.value.key" />
        </div>

        <div v-else-if="section === 'sla'" class="mt-6">
          <SlaScopePicker v-model="slaScope" :it-service-key="itService.data.value.key" />
          <PlanSlaEditor
            v-if="scopedPlan"
            :key="slaScope"
            class="mt-4"
            :it-service-key="itService.data.value.key"
            :plan="scopedPlan"
          />
          <TypeSlaEditor
            v-else-if="scopedType"
            :key="slaScope"
            class="mt-4"
            :it-service-key="itService.data.value.key"
            :request-type-id="scopedType"
          />
          <SlaMetricsEditor v-else class="mt-4" :it-service-key="itService.data.value.key" />
        </div>

        <div v-else-if="section === 'portal'" class="mt-6">
          <PortalLookEditor :it-service="itService.data.value" />
        </div>

        <div v-else-if="section === 'email'" class="mt-6">
          <EmailChannelEditor :it-service-key="itService.data.value.key" />
        </div>

        <div v-else-if="section === 'webhooks'" class="mt-6">
          <WebhookEditor :it-service-key="itService.data.value.key" />
        </div>

        <div v-else-if="section === 'notices'" class="mt-6">
          <CustomerNoticesEditor :it-service-key="itService.data.value.key" />
        </div>

        <div v-else-if="section === 'automation'" class="mt-6">
          <AutomationRules :it-service-key="itService.data.value.key" />
        </div>

        <div
          v-else-if="section === 'requestTypes'"
          class="mt-6 grid gap-6 lg:grid-cols-[16rem_minmax(0,1fr)]"
        >
          <nav :aria-label="t('itServiceAdmin.requestTypes')">
            <div class="flex items-center justify-between">
              <h2 class="text-sm font-semibold">{{ t('itServiceAdmin.requestTypes') }}</h2>
            </div>
            <ul class="mt-3 space-y-1">
              <li v-for="type in requestTypes.data.value" :key="type.id">
                <button
                  type="button"
                  data-test="request-type"
                  class="w-full rounded-lg px-3 py-2 text-left text-sm transition hover:bg-white dark:hover:bg-slate-900"
                  :class="
                    type.id === selectedId
                      ? 'bg-white font-semibold shadow-xs ring-1 ring-slate-200 dark:bg-slate-900 dark:ring-slate-800'
                      : ''
                  "
                  @click="select(type.id)"
                >
                  {{ type.name }}
                  <span class="block text-xs font-normal text-slate-500">
                    {{ t(`request.workCategory.${type.workCategory}`) }} ·
                    {{ t('itServiceAdmin.fieldCount', { count: type.fields.length }) }}
                  </span>
                </button>
              </li>
            </ul>
            <p
              v-if="requestTypes.data.value?.length === 0"
              class="mt-3 text-sm text-slate-500 dark:text-slate-400"
            >
              {{ t('itServiceAdmin.noRequestTypes') }}
            </p>
            <button
              type="button"
              :class="[secondaryButtonClass, 'mt-3 w-full']"
              @click="select(NEW)"
            >
              + {{ t('itServiceAdmin.newRequestType') }}
            </button>
          </nav>

          <div v-if="selected !== undefined" class="min-w-0 space-y-6">
            <RequestTypeEditor
              :key="selectedId"
              :it-service-key="itService.data.value.key"
              :request-type="selected"
              :groups="groups"
              @saved="(saved) => select(saved.id)"
              @deleted="select(undefined)"
            />
            <RequestTypeOption
              v-if="selected !== null"
              :key="`option-${selected.id}`"
              :it-service-key="itService.data.value.key"
              :request-type-id="selected.id"
            />
            <TaskTemplatesEditor
              v-if="selected !== null"
              :key="`tasks-${selected.id}`"
              :it-service-key="itService.data.value.key"
              :request-type-id="selected.id"
            />
          </div>
          <p v-else :class="[emptyStateClass, 'mt-0']">
            {{ t('itServiceAdmin.pickRequestType') }}
          </p>
        </div>
      </template>
    </QueryState>
  </section>
</template>
