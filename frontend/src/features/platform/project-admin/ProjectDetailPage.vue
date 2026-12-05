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
import {
  useProject,
  useRequestTypes,
  useUpdateProject,
  type RequestType,
} from '@/features/platform/project'
import { StaffFieldEditor } from '@/features/service-desk/staff-field'
import { TeamEditor } from '@/features/platform/team'
import AutomationRules from './AutomationRules.vue'
import BusinessCalendarEditor from './BusinessCalendarEditor.vue'
import CustomerNoticesEditor from './CustomerNoticesEditor.vue'
import EmailChannelEditor from './EmailChannelEditor.vue'
import PortalAccessEditor from './PortalAccessEditor.vue'
import ProjectAgentsEditor from './ProjectAgentsEditor.vue'
import PortalLookEditor from './PortalLookEditor.vue'
import RequestTypeEditor from './RequestTypeEditor.vue'
import { RequestTypeService } from '@/features/configuration/contract'
import { TaskTemplatesEditor } from '@/features/service-desk/task'
import PlanSlaEditor from './PlanSlaEditor.vue'
import { usePlanSlas } from './plan-sla-api'
import SlaGoalsEditor from './SlaGoalsEditor.vue'
import { planOf, requestTypeOf, type SlaScope } from './sla-scope'
import SlaMetricsEditor from './SlaMetricsEditor.vue'
import SlaScopePicker from './SlaScopePicker.vue'
import WebhookEditor from './WebhookEditor.vue'
import WorkflowEditor from './WorkflowEditor.vue'

const props = defineProps<{ projectKey: string }>()

const { t } = useI18n()
const route = useRoute()
const router = useRouter()
const project = useProject(() => props.projectKey)
const requestTypes = useRequestTypes(() => props.projectKey)
const groups = computed(() => [
  ...new Set(
    (requestTypes.data.value ?? []).map((type) => type.group).filter((group) => group !== ''),
  ),
])
const updateProject = useUpdateProject(() => props.projectKey)
const slaScope = ref<SlaScope>('')
watch(
  () => props.projectKey,
  () => {
    slaScope.value = ''
  },
)
const planSlas = usePlanSlas(() => props.projectKey)
const scopedPlan = computed(() =>
  (planSlas.data.value ?? []).find((plan) => plan.planId === planOf(slaScope.value)),
)

const sections = [
  'requestTypes',
  'workflow',
  'teams',
  'staffFields',
  'calendar',
  'sla',
  'portal',
  'email',
  'webhooks',
  'notices',
  'automation',
] as const
type Section = (typeof sections)[number]
const section = computed<Section>(
  () => sections.find((candidate) => candidate === route.query.section) ?? 'requestTypes',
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
  await router.replace({ query: id === undefined ? {} : { type: id } })
}

const settingsOpen = ref(false)
const name = ref('')
const description = ref('')
watch(
  () => project.data.value,
  (current) => {
    name.value = current?.name ?? ''
    description.value = current?.description ?? ''
  },
  { immediate: true },
)

function saveSettings() {
  updateProject.mutate(
    { name: name.value.trim(), description: description.value.trim() },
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
      :to="{ name: 'admin-projects' }"
      class="text-sm text-slate-500 hover:text-slate-700 dark:text-slate-400"
    >
      ← {{ t('projectAdmin.projects') }}
    </RouterLink>

    <QueryState :queries="[project]">
      <template v-if="project.data.value">
        <header class="mt-3 flex flex-wrap items-start justify-between gap-4">
          <div>
            <div class="flex items-center gap-2">
              <span
                class="rounded-md bg-brand-50 px-1.5 py-0.5 font-mono text-xs font-semibold text-brand-700 dark:bg-brand-500/15 dark:text-brand-100"
              >
                {{ project.data.value.key }}
              </span>
              <h1 class="text-2xl font-bold">{{ project.data.value.name }}</h1>
            </div>
            <p class="mt-1 text-sm text-slate-500 dark:text-slate-400">
              {{ project.data.value.description }}
            </p>
          </div>
          <button type="button" :class="secondaryButtonClass" @click="settingsOpen = !settingsOpen">
            {{ t('projectAdmin.settings') }}
          </button>
        </header>

        <form
          v-if="settingsOpen"
          :class="[cardClass, 'mt-4 grid gap-4 p-5 sm:grid-cols-[1fr_2fr_auto] sm:items-end']"
          @submit.prevent="saveSettings"
        >
          <div class="space-y-1.5">
            <label for="settings-name" class="block text-sm font-medium">
              {{ t('projectAdmin.name') }}
            </label>
            <input id="settings-name" v-model="name" :class="inputClass" />
          </div>
          <div class="space-y-1.5">
            <label for="settings-description" class="block text-sm font-medium">
              {{ t('projectAdmin.description') }}
            </label>
            <input id="settings-description" v-model="description" :class="inputClass" />
          </div>
          <button
            type="submit"
            :class="primaryButtonClass"
            :disabled="name.trim() === '' || updateProject.isPending.value"
          >
            {{ t('common.save') }}
          </button>
        </form>

        <nav
          :aria-label="t('projectAdmin.settings')"
          class="mt-8 flex flex-wrap gap-x-1 border-b border-slate-200 dark:border-slate-800"
        >
          <RouterLink
            v-for="item in sections"
            :key="item"
            :to="{ query: item === 'requestTypes' ? {} : { section: item } }"
            :aria-current="section === item ? 'page' : undefined"
            class="-mb-px border-b-2 px-3 py-2 text-sm font-medium whitespace-nowrap transition"
            :class="
              section === item
                ? 'border-brand-600 text-brand-700 dark:text-brand-100'
                : 'border-transparent text-slate-500 hover:text-slate-700 dark:text-slate-400'
            "
          >
            {{ t(`projectAdmin.sections.${item}`) }}
          </RouterLink>
        </nav>

        <div v-if="section === 'workflow'" class="mt-6">
          <WorkflowEditor :project-key="project.data.value.key" />
        </div>

        <div v-else-if="section === 'teams'" class="mt-6">
          <ProjectAgentsEditor :project-key="project.data.value.key" />
          <TeamEditor class="mt-10" :project-key="project.data.value.key" />
        </div>

        <div v-else-if="section === 'staffFields'" class="mt-6">
          <StaffFieldEditor :project-key="project.data.value.key" />
        </div>

        <div v-else-if="section === 'calendar'" class="mt-6">
          <BusinessCalendarEditor :project-key="project.data.value.key" />
        </div>

        <div v-else-if="section === 'sla'" class="mt-6">
          <SlaScopePicker v-model="slaScope" :project-key="project.data.value.key" />
          <PlanSlaEditor
            v-if="scopedPlan"
            :key="slaScope"
            class="mt-4"
            :project-key="project.data.value.key"
            :plan="scopedPlan"
          />
          <SlaGoalsEditor
            v-else
            :key="slaScope"
            class="mt-4"
            :project-key="project.data.value.key"
            :request-type-id="requestTypeOf(slaScope)"
          />
          <SlaMetricsEditor
            v-if="slaScope === ''"
            class="mt-10"
            :project-key="project.data.value.key"
          />
        </div>

        <div v-else-if="section === 'portal'" class="mt-6">
          <PortalLookEditor :project="project.data.value" />
          <PortalAccessEditor class="mt-10" :project-key="project.data.value.key" />
        </div>

        <div v-else-if="section === 'email'" class="mt-6">
          <EmailChannelEditor :project-key="project.data.value.key" />
        </div>

        <div v-else-if="section === 'webhooks'" class="mt-6">
          <WebhookEditor :project-key="project.data.value.key" />
        </div>

        <div v-else-if="section === 'notices'" class="mt-6">
          <CustomerNoticesEditor :project-key="project.data.value.key" />
        </div>

        <div v-else-if="section === 'automation'" class="mt-6">
          <AutomationRules :project-key="project.data.value.key" />
        </div>

        <div v-else class="mt-6 grid gap-6 lg:grid-cols-[16rem_minmax(0,1fr)]">
          <nav :aria-label="t('projectAdmin.requestTypes')">
            <div class="flex items-center justify-between">
              <h2 class="text-sm font-semibold">{{ t('projectAdmin.requestTypes') }}</h2>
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
                    {{ t('projectAdmin.fieldCount', { count: type.fields.length }) }}
                  </span>
                </button>
              </li>
            </ul>
            <p
              v-if="requestTypes.data.value?.length === 0"
              class="mt-3 text-sm text-slate-500 dark:text-slate-400"
            >
              {{ t('projectAdmin.noRequestTypes') }}
            </p>
            <button
              type="button"
              :class="[secondaryButtonClass, 'mt-3 w-full']"
              @click="select(NEW)"
            >
              + {{ t('projectAdmin.newRequestType') }}
            </button>
          </nav>

          <div v-if="selected !== undefined" class="min-w-0 space-y-6">
            <RequestTypeEditor
              :key="selectedId"
              :project-key="project.data.value.key"
              :request-type="selected"
              :groups="groups"
              @saved="(saved) => select(saved.id)"
              @deleted="select(undefined)"
            />
            <RequestTypeService
              v-if="selected !== null"
              :key="`service-${selected.id}`"
              :project-key="project.data.value.key"
              :request-type-id="selected.id"
            />
            <TaskTemplatesEditor
              v-if="selected !== null"
              :key="`tasks-${selected.id}`"
              :project-key="project.data.value.key"
              :request-type-id="selected.id"
            />
          </div>
          <p v-else :class="[emptyStateClass, 'mt-0']">
            {{ t('projectAdmin.pickRequestType') }}
          </p>
        </div>
      </template>
    </QueryState>
  </section>
</template>
