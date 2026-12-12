<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useRoute, useRouter } from 'vue-router'
import {
  cardClass,
  inputClass,
  primaryButtonClass,
  secondaryButtonClass,
} from '@/shared/ui/classes'
import EmptyState from '@/shared/ui/EmptyState.vue'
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
import { PortalLink, useDepartments } from '@/features/platform/department'
import {
  useItService,
  useRequestTypes,
  useUpdateItService,
  type RequestType,
} from '@/features/platform/it-service'
import { StaffFieldEditor } from '@/features/service-desk/staff-field'
import DepartmentSelect from './DepartmentSelect.vue'
import AutomationRules from './AutomationRules.vue'
import PastRequestImportPanel from './PastRequestImportPanel.vue'
import RecurringWorkEditor from './RecurringWorkEditor.vue'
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
import AppPage from '@/shared/ui/AppPage.vue'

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
const department = computed(() =>
  (departments.data.value ?? []).find(
    (candidate) => candidate.id === itService.data.value?.departmentId,
  ),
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
  'recurringWork',
  'pastRequests',
] as const
type Section = (typeof viewSections)[number] | (typeof settingSections)[number]
const sections = computed<Section[]>(() => [
  ...viewSections.filter((item) => item !== 'contracts' || manageable.value),
  ...(manageable.value
    ? settingSections.filter((item) => item !== 'pastRequests' || isAdmin.value)
    : []),
])
const sectionGroups = computed(() =>
  (
    [
      ['view', ['overview', 'offering', 'contracts', 'assets']],
      ['intake', ['requestTypes', 'workflow', 'staffFields', 'portal', 'email', 'pastRequests']],
      ['slaAndNotices', ['sla', 'notices']],
      ['integrations', ['webhooks', 'automation', 'recurringWork']],
    ] as const
  )
    .map(([group, items]) => ({
      group,
      items: items.filter((item) => sections.value.includes(item)),
    }))
    .filter((group) => group.items.length > 0),
)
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
const repliesNeedApproval = ref(false)
watch(
  () => itService.data.value,
  (current) => {
    name.value = current?.name ?? ''
    description.value = current?.description ?? ''
    departmentId.value = current?.departmentId ?? ''
    repliesNeedApproval.value = current?.repliesNeedApproval ?? false
  },
  { immediate: true },
)

function saveSettings() {
  updateItService.mutate(
    {
      name: name.value.trim(),
      description: description.value.trim(),
      departmentId: departmentId.value,
      repliesNeedApproval: repliesNeedApproval.value,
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
  <AppPage
    width="wide"
    :heading="itService.data.value?.name ?? ''"
    :back="{ to: { name: 'services' }, label: t('serviceCatalog.title') }"
  >
    <QueryState :queries="[itService]" :not-found="t('itServiceAdmin.notFound')">
      <template v-if="itService.data.value">
        <header class="mt-3 flex flex-wrap items-start justify-between gap-4">
          <div>
            <div class="flex items-center gap-2">
              <span
                class="rounded-md bg-primary-soft px-1.5 py-0.5 font-mono text-xs font-semibold text-primary-strong"
              >
                {{ itService.data.value.key }}
              </span>
              <h1 class="text-2xl font-bold">{{ itService.data.value.name }}</h1>
            </div>
            <p class="mt-1 text-sm text-muted">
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
          <div class="space-y-1 sm:col-span-4">
            <label class="flex items-center gap-2 text-sm font-medium">
              <input v-model="repliesNeedApproval" type="checkbox" class="size-4" />
              {{ t('itServiceAdmin.replyApprovalOption') }}
            </label>
            <p class="text-xs text-muted">{{ t('itServiceAdmin.replyApprovalHint') }}</p>
          </div>
          <p v-if="updateItService.isError.value" role="alert" class="text-sm text-danger">
            {{ t('common.saveFailed') }}
          </p>
        </form>

        <div class="mt-8 lg:grid lg:grid-cols-[11rem_minmax(0,1fr)] lg:items-start lg:gap-8">
          <nav
            :aria-label="t('itServiceAdmin.settings')"
            class="flex flex-wrap gap-x-6 gap-y-3 border-b border-line pb-3 lg:flex-col lg:border-b-0 lg:pb-0"
          >
            <div
              v-for="group in sectionGroups"
              :key="group.group"
              role="group"
              :aria-label="t(`itServiceAdmin.sectionGroups.${group.group}`)"
            >
              <p aria-hidden="true" class="px-2 pb-1 text-xs font-semibold text-muted">
                {{ t(`itServiceAdmin.sectionGroups.${group.group}`) }}
              </p>
              <ul class="flex flex-wrap gap-1 lg:flex-col">
                <li v-for="item in group.items" :key="item">
                  <RouterLink
                    :to="{ query: item === 'overview' ? {} : { section: item } }"
                    :aria-current="section === item ? 'page' : undefined"
                    class="block rounded-lg px-2 py-1.5 text-sm whitespace-nowrap transition"
                    :class="
                      section === item
                        ? 'bg-primary-soft font-semibold text-primary-strong'
                        : 'text-secondary hover:bg-sunken hover:text-ink'
                    "
                  >
                    {{ t(`itServiceAdmin.sections.${item}`) }}
                  </RouterLink>
                </li>
              </ul>
            </div>
          </nav>
          <div class="min-w-0 lg:-mt-6">
            <div v-if="section === 'overview'" class="mt-6 space-y-6">
              <dl class="grid gap-4 sm:grid-cols-3">
                <div>
                  <dt class="text-xs font-medium text-muted">
                    {{ t('itServiceAdmin.department') }}
                  </dt>
                  <dd class="mt-1 text-sm">{{ department?.name ?? '—' }}</dd>
                  <dd v-if="department?.portalUrl" class="mt-1">
                    <PortalLink
                      :url="department.portalUrl"
                      :label="t('department.portal.openLabel', { name: department.name })"
                    />
                  </dd>
                </div>
                <div v-if="entry">
                  <dt class="text-xs font-medium text-muted">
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
                  <dt class="text-xs font-medium text-muted">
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
                      class="mt-1 text-sm text-danger"
                    >
                      {{ t('common.saveFailed') }}
                    </p>
                  </dd>
                </div>
                <div>
                  <dt class="text-xs font-medium text-muted">
                    {{ t('itServiceAdmin.replyApproval') }}
                  </dt>
                  <dd class="mt-1 text-sm">
                    {{
                      itService.data.value.repliesNeedApproval
                        ? t('itServiceAdmin.replyApprovalOn')
                        : t('itServiceAdmin.replyApprovalOff')
                    }}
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

            <div v-else-if="section === 'recurringWork'" class="mt-6">
              <RecurringWorkEditor :it-service-key="itService.data.value.key" />
            </div>

            <div v-else-if="section === 'pastRequests'" class="mt-6">
              <PastRequestImportPanel
                :it-service-key="itService.data.value.key"
                :request-types="requestTypes.data.value ?? []"
              />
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
                      class="w-full rounded-lg px-3 py-2 text-left text-sm transition hover:bg-surface"
                      :class="
                        type.id === selectedId
                          ? 'bg-surface font-semibold shadow-xs ring-1 ring-line'
                          : ''
                      "
                      @click="select(type.id)"
                    >
                      {{ type.name }}
                      <span class="block text-xs font-normal text-muted">
                        {{ t(`request.workCategory.${type.workCategory}`) }} ·
                        {{ t('itServiceAdmin.fieldCount', { count: type.fields.length }) }}
                      </span>
                    </button>
                  </li>
                </ul>
                <p v-if="requestTypes.data.value?.length === 0" class="mt-3 text-sm text-muted">
                  {{ t('itServiceAdmin.noRequestTypes') }}
                </p>
                <button
                  type="button"
                  :class="[secondaryButtonClass, 'mt-3 w-full']"
                  @click="select(NEW)"
                >
                  {{ t('itServiceAdmin.newRequestType') }}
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
              <EmptyState v-else :message="t('itServiceAdmin.pickRequestType')" />
            </div>
          </div>
        </div>
      </template>
    </QueryState>
  </AppPage>
</template>
