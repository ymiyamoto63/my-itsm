<script setup lang="ts">
import { computed, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { useCustomers, type Customer } from '@/features/service-desk/on-behalf'
import { useOrganizations } from '@/features/platform/organization'
import { HttpError } from '@/shared/api/http'
import {
  cardClass,
  inputClass,
  primaryButtonClass,
  quietButtonClass,
  secondaryButtonClass,
} from '@/shared/ui/classes'
import QueryState from '@/shared/ui/QueryState.vue'
import {
  portalAccesses,
  usePortalAccess,
  useSavePortalAccess,
  type PortalAccess,
  type PortalAccessInput,
} from './portal-access-api'

const props = defineProps<{ projectKey: string }>()

const { t } = useI18n()
const current = usePortalAccess(() => props.projectKey)
const organizations = useOrganizations()
const save = useSavePortalAccess(() => props.projectKey)

const access = ref<PortalAccess>('EVERYONE')
const customers = ref<Customer[]>([])
const organizationIds = ref<string[]>([])
const baseline = ref('')
const search = ref('')
const found = useCustomers(search)

function inputOf(): PortalAccessInput {
  return {
    access: access.value,
    customerIds: [...customers.value.map((customer) => customer.id)].sort(),
    organizationIds: [...organizationIds.value].sort(),
  }
}

watch(
  () => current.data.value,
  (audience) => {
    if (audience === undefined) return
    access.value = audience.access
    customers.value = [...audience.customers]
    organizationIds.value = audience.organizations.map((organization) => organization.id)
    baseline.value = JSON.stringify(inputOf())
  },
  { immediate: true },
)

const dirty = computed(() => JSON.stringify(inputOf()) !== baseline.value)
const candidates = computed(() =>
  (found.data.value ?? []).filter(
    (candidate) => !customers.value.some((customer) => customer.id === candidate.id),
  ),
)
const saveError = computed(() => {
  const error = save.error.value
  if (error === null) return null
  return error instanceof HttpError && error.detail !== undefined
    ? error.detail
    : t('common.saveFailed')
})

function invite(customer: Customer) {
  customers.value.push(customer)
  search.value = ''
}

function uninvite(id: string) {
  customers.value = customers.value.filter((customer) => customer.id !== id)
}
</script>

<template>
  <QueryState :queries="[current, organizations]">
    <form
      :class="[cardClass, 'max-w-3xl space-y-5 p-5']"
      :aria-label="t('projectAdmin.portalAccess.title')"
      @submit.prevent="save.mutate(inputOf())"
    >
      <div>
        <h2 class="text-base font-semibold">{{ t('projectAdmin.portalAccess.title') }}</h2>
        <p class="mt-1 text-sm text-slate-500 dark:text-slate-400">
          {{ t('projectAdmin.portalAccess.lead') }}
        </p>
      </div>
      <fieldset class="space-y-2 text-sm">
        <legend class="sr-only">{{ t('projectAdmin.portalAccess.title') }}</legend>
        <label v-for="option in portalAccesses" :key="option" class="flex items-center gap-2">
          <input v-model="access" type="radio" name="portal-access" :value="option" />
          {{ t(`projectAdmin.portalAccess.accesses.${option}`) }}
        </label>
      </fieldset>

      <template v-if="access === 'INVITED'">
        <fieldset class="text-sm">
          <legend class="font-medium">{{ t('projectAdmin.portalAccess.organizations') }}</legend>
          <p
            v-if="(organizations.data.value ?? []).length === 0"
            class="mt-1 text-slate-500 dark:text-slate-400"
          >
            {{ t('projectAdmin.portalAccess.noOrganizations') }}
          </p>
          <div class="mt-1 flex flex-wrap gap-x-4 gap-y-1">
            <label
              v-for="organization in organizations.data.value ?? []"
              :key="organization.id"
              class="flex items-center gap-2"
            >
              <input
                v-model="organizationIds"
                type="checkbox"
                :value="organization.id"
                class="size-4 rounded border-slate-300 dark:border-slate-600"
              />
              {{ organization.name }}
            </label>
          </div>
        </fieldset>

        <div class="space-y-2 text-sm">
          <p class="font-medium">{{ t('projectAdmin.portalAccess.customers') }}</p>
          <ul
            v-if="customers.length > 0"
            :aria-label="t('projectAdmin.portalAccess.customers')"
            class="space-y-1"
          >
            <li
              v-for="customer in customers"
              :key="customer.id"
              class="flex items-center justify-between gap-2"
            >
              <span>
                {{ customer.displayName }}
                <span class="text-xs text-slate-500 dark:text-slate-400">{{ customer.email }}</span>
              </span>
              <button type="button" :class="quietButtonClass" @click="uninvite(customer.id)">
                {{ t('projectAdmin.portalAccess.uninvite', { name: customer.displayName }) }}
              </button>
            </li>
          </ul>
          <label class="block">
            <span class="sr-only">{{ t('projectAdmin.portalAccess.search') }}</span>
            <input
              v-model="search"
              type="search"
              :placeholder="t('projectAdmin.portalAccess.search')"
              :aria-label="t('projectAdmin.portalAccess.search')"
              :class="inputClass"
            />
          </label>
          <ul v-if="candidates.length > 0" class="space-y-1">
            <li
              v-for="candidate in candidates"
              :key="candidate.id"
              class="flex items-center justify-between gap-2"
            >
              <span>
                {{ candidate.displayName }}
                <span class="text-xs text-slate-500 dark:text-slate-400">{{
                  candidate.email
                }}</span>
              </span>
              <button type="button" :class="secondaryButtonClass" @click="invite(candidate)">
                {{ t('projectAdmin.portalAccess.invite', { name: candidate.displayName }) }}
              </button>
            </li>
          </ul>
        </div>
      </template>

      <div class="flex flex-wrap items-center gap-3">
        <button
          type="submit"
          :class="primaryButtonClass"
          :disabled="!dirty || save.isPending.value"
        >
          {{ save.isPending.value ? t('common.saving') : t('common.save') }}
        </button>
        <span v-if="dirty" class="text-sm text-amber-700 dark:text-amber-400">
          {{ t('common.unsaved') }}
        </span>
        <span
          v-else-if="save.isSuccess.value"
          role="status"
          class="text-sm text-emerald-700 dark:text-emerald-400"
        >
          {{ t('projectAdmin.portalAccess.saved') }}
        </span>
        <p v-if="saveError" role="alert" class="w-full text-sm text-red-600 dark:text-red-400">
          {{ saveError }}
        </p>
      </div>
    </form>
  </QueryState>
</template>
