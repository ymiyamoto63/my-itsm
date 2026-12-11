<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { HttpError } from '@/shared/api/http'
import { inputClass, primaryButtonClass, secondaryButtonClass } from '@/shared/ui/classes'
import EmptyState from '@/shared/ui/EmptyState.vue'
import QueryState from '@/shared/ui/QueryState.vue'
import { useCreateCompany, useCreateOrganization, useCustomerCompanies } from './api'
import CompanyDetails from './CompanyDetails.vue'
import OrganizationDetails from './OrganizationDetails.vue'
import AppPage from '@/shared/ui/AppPage.vue'
import CustomerImportPanel from './CustomerImportPanel.vue'

interface Selection {
  kind: 'company' | 'organization'
  id: string
}

const { t } = useI18n()
const companies = useCustomerCompanies()
const createCompany = useCreateCompany()
const createOrganization = useCreateOrganization()

const selection = ref<Selection>()
const newCompanyName = ref('')
const newOrganizationName = ref('')
const newOrganizationCompany = ref('')
const failure = ref<Error | null>(null)
const importing = ref(false)

const selectedCompany = computed(() => {
  const current = selection.value
  if (current?.kind !== 'company') return undefined
  return companies.data.value?.find((company) => company.id === current.id)
})

const selectedOrganization = computed(() => {
  const current = selection.value
  if (current?.kind !== 'organization') return undefined
  for (const company of companies.data.value ?? []) {
    const organization = company.organizations.find((candidate) => candidate.id === current.id)
    if (organization !== undefined) return { organization, company }
  }
  return undefined
})

const error = computed(() => {
  const latest = createCompany.error.value ?? createOrganization.error.value ?? failure.value
  if (latest === null) return null
  return latest instanceof HttpError && latest.detail !== undefined
    ? latest.detail
    : t('organization.failed')
})

function isSelected(kind: Selection['kind'], id: string) {
  return selection.value?.kind === kind && selection.value.id === id
}

function select(kind: Selection['kind'], id: string) {
  failure.value = null
  importing.value = false
  selection.value = { kind, id }
}

function addCompany() {
  createCompany.mutate(newCompanyName.value.trim(), {
    onSuccess: (company) => {
      newCompanyName.value = ''
      select('company', company.id)
    },
  })
}

function addOrganization() {
  createOrganization.mutate(
    {
      name: newOrganizationName.value.trim(),
      companyId: newOrganizationCompany.value === '' ? undefined : newOrganizationCompany.value,
    },
    {
      onSuccess: (organization) => {
        newOrganizationName.value = ''
        select('organization', organization.id)
      },
    },
  )
}

function deselect() {
  selection.value = undefined
}

function startImporting() {
  failure.value = null
  selection.value = undefined
  importing.value = true
}
</script>

<template>
  <AppPage width="wide" :title="t('organization.title')" :lead="t('organization.lead')">
    <template #actions>
      <button type="button" :class="secondaryButtonClass" @click="startImporting">
        {{ t('organization.importCsv') }}
      </button>
    </template>
    <p v-if="error" role="alert" class="mt-4 text-sm text-danger">
      {{ error }}
    </p>

    <QueryState :queries="[companies]">
      <div class="mt-8 grid gap-6 lg:grid-cols-[20rem_1fr]">
        <div class="space-y-4">
          <form class="space-y-2" @submit.prevent="addOrganization">
            <input
              v-model="newOrganizationName"
              :aria-label="t('organization.name')"
              :placeholder="t('organization.name')"
              :class="inputClass"
            />
            <div class="flex gap-2">
              <select
                v-model="newOrganizationCompany"
                :aria-label="t('organization.company.of')"
                :class="inputClass"
              >
                <option value="">{{ t('organization.company.sameName') }}</option>
                <option
                  v-for="company in companies.data.value"
                  :key="company.id"
                  :value="company.id"
                >
                  {{ company.name }}
                </option>
              </select>
              <button
                type="submit"
                :class="[primaryButtonClass, 'shrink-0']"
                :disabled="newOrganizationName.trim() === '' || createOrganization.isPending.value"
              >
                {{ t('organization.create') }}
              </button>
            </div>
          </form>
          <form class="flex gap-2" @submit.prevent="addCompany">
            <input
              v-model="newCompanyName"
              :aria-label="t('organization.company.name')"
              :placeholder="t('organization.company.name')"
              :class="inputClass"
            />
            <button
              type="submit"
              :class="[secondaryButtonClass, 'shrink-0']"
              :disabled="newCompanyName.trim() === '' || createCompany.isPending.value"
            >
              {{ t('organization.company.create') }}
            </button>
          </form>
          <EmptyState
            v-if="companies.data.value?.length === 0"
            class="mt-6"
            :message="t('organization.none')"
          />
          <nav v-else :aria-label="t('organization.title')">
            <ul class="space-y-3 text-sm">
              <li v-for="company in companies.data.value" :key="company.id">
                <button
                  type="button"
                  class="w-full rounded-md px-3 py-1.5 text-left text-xs font-semibold tracking-wide uppercase transition hover:bg-sunken hover:text-secondary"
                  :class="
                    isSelected('company', company.id) ? 'bg-sunken text-secondary' : 'text-muted'
                  "
                  :aria-label="t('organization.company.entry', { name: company.name })"
                  :aria-current="isSelected('company', company.id) ? 'true' : undefined"
                  @click="select('company', company.id)"
                >
                  {{ company.name }}
                </button>
                <ul class="mt-1 space-y-1 border-l border-line pl-2">
                  <li v-for="organization in company.organizations" :key="organization.id">
                    <button
                      type="button"
                      class="w-full rounded-md px-3 py-2 text-left transition hover:bg-sunken"
                      :class="{
                        'bg-sunken font-semibold': isSelected('organization', organization.id),
                      }"
                      :aria-current="
                        isSelected('organization', organization.id) ? 'true' : undefined
                      "
                      @click="select('organization', organization.id)"
                    >
                      {{ organization.name }}
                    </button>
                  </li>
                  <li
                    v-if="company.organizations.length === 0"
                    class="px-3 py-1 text-xs text-faint"
                  >
                    {{ t('organization.company.noOrganizations') }}
                  </li>
                </ul>
              </li>
            </ul>
          </nav>
        </div>

        <CustomerImportPanel v-if="importing" @close="importing = false" />
        <OrganizationDetails
          v-else-if="selectedOrganization"
          :key="selectedOrganization.organization.id"
          :organization="selectedOrganization.organization"
          :company="selectedOrganization.company"
          :companies="companies.data.value ?? []"
          @deleted="deselect"
          @failed="failure = $event"
        />
        <CompanyDetails
          v-else-if="selectedCompany"
          :key="selectedCompany.id"
          :company="selectedCompany"
          @deleted="deselect"
          @failed="failure = $event"
        />
        <EmptyState v-else :message="t('organization.pick')" />
      </div>
    </QueryState>
  </AppPage>
</template>
