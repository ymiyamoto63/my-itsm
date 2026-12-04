<script setup lang="ts">
import { computed, ref } from 'vue'
import { useI18n } from 'vue-i18n'
import { HttpError } from '@/shared/api/http'
import {
  emptyStateClass,
  inputClass,
  primaryButtonClass,
  secondaryButtonClass,
} from '@/shared/ui/classes'
import QueryState from '@/shared/ui/QueryState.vue'
import { useCreateCompany, useCreateOrganization, useCustomerCompanies } from './api'
import CompanyDetails from './CompanyDetails.vue'
import OrganizationDetails from './OrganizationDetails.vue'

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
</script>

<template>
  <section class="mx-auto max-w-7xl px-6 py-10">
    <h1 class="text-2xl font-bold">{{ t('organization.title') }}</h1>
    <p class="mt-1 max-w-3xl text-sm text-slate-500 dark:text-slate-400">
      {{ t('organization.lead') }}
    </p>
    <p v-if="error" role="alert" class="mt-4 text-sm text-red-600 dark:text-red-400">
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
          <p v-if="companies.data.value?.length === 0" :class="emptyStateClass">
            {{ t('organization.none') }}
          </p>
          <nav v-else :aria-label="t('organization.title')">
            <ul class="space-y-3 text-sm">
              <li v-for="company in companies.data.value" :key="company.id">
                <button
                  type="button"
                  class="w-full rounded-md px-3 py-1.5 text-left text-xs font-semibold tracking-wide text-slate-500 uppercase transition hover:bg-slate-100 dark:text-slate-400 dark:hover:bg-slate-800"
                  :class="{ 'bg-slate-100 dark:bg-slate-800': isSelected('company', company.id) }"
                  :aria-label="t('organization.company.entry', { name: company.name })"
                  :aria-current="isSelected('company', company.id) ? 'true' : undefined"
                  @click="select('company', company.id)"
                >
                  {{ company.name }}
                </button>
                <ul class="mt-1 space-y-1 border-l border-slate-200 pl-2 dark:border-slate-700">
                  <li v-for="organization in company.organizations" :key="organization.id">
                    <button
                      type="button"
                      class="w-full rounded-md px-3 py-2 text-left transition hover:bg-slate-100 dark:hover:bg-slate-800"
                      :class="{
                        'bg-slate-100 font-semibold dark:bg-slate-800': isSelected(
                          'organization',
                          organization.id,
                        ),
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
                    class="px-3 py-1 text-xs text-slate-400 dark:text-slate-500"
                  >
                    {{ t('organization.company.noOrganizations') }}
                  </li>
                </ul>
              </li>
            </ul>
          </nav>
        </div>

        <OrganizationDetails
          v-if="selectedOrganization"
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
        <p v-else :class="[emptyStateClass, 'mt-0']">{{ t('organization.pick') }}</p>
      </div>
    </QueryState>
  </section>
</template>
