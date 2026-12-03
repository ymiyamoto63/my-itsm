<script setup lang="ts">
import { computed, reactive, ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { HttpError } from '@/shared/api/http'
import {
  cardClass,
  emptyStateClass,
  inputClass,
  primaryButtonClass,
  secondaryButtonClass,
} from '@/shared/ui/classes'
import QueryState from '@/shared/ui/QueryState.vue'
import {
  useDeleteServiceAccount,
  usePlaces,
  useSaveServiceAccount,
  useServiceAccounts,
  type ServiceAccount,
  type ServiceAccountInput,
} from './api'
import PlacesPanel from './PlacesPanel.vue'
import ServiceAccountMembers from './ServiceAccountMembers.vue'

const { t } = useI18n()
const accounts = useServiceAccounts()
const sites = usePlaces('sites')
const departments = usePlaces('departments')
const save = useSaveServiceAccount()
const deleteAccount = useDeleteServiceAccount()

const selectedId = ref<string | null>(null)
const selected = computed(() =>
  accounts.data.value?.find((account) => account.id === selectedId.value),
)
const form = reactive<ServiceAccountInput>({ name: '', siteId: null, departmentId: null })

function fill(account: ServiceAccount | undefined) {
  form.name = account?.name ?? ''
  form.siteId = account?.site?.id ?? null
  form.departmentId = account?.department?.id ?? null
}
watch(selected, fill)

const error = computed(() => {
  const failure = save.error.value ?? deleteAccount.error.value
  if (failure === null) return null
  return failure instanceof HttpError && failure.detail !== undefined
    ? failure.detail
    : t('serviceAccount.failed')
})

function startNew() {
  selectedId.value = null
  fill(undefined)
}

function submit() {
  save.mutate(
    { id: selectedId.value, input: { ...form, name: form.name.trim() } },
    {
      onSuccess: (account) => {
        selectedId.value = account.id
      },
    },
  )
}

function removeSelected() {
  const account = selected.value
  if (
    account === undefined ||
    !window.confirm(t('serviceAccount.deleteConfirm', { name: account.name }))
  ) {
    return
  }
  deleteAccount.mutate(account.id, { onSuccess: startNew })
}

const placeLabel = (account: ServiceAccount) =>
  [account.site?.name, account.department?.name].filter((name) => name !== undefined).join(' / ')
</script>

<template>
  <section class="mx-auto max-w-7xl px-6 py-10">
    <h1 class="text-2xl font-bold">{{ t('serviceAccount.title') }}</h1>
    <p class="mt-1 max-w-3xl text-sm text-slate-500 dark:text-slate-400">
      {{ t('serviceAccount.lead') }}
    </p>

    <div class="mt-8 grid gap-6 md:grid-cols-2">
      <PlacesPanel kind="sites" />
      <PlacesPanel kind="departments" />
    </div>

    <h2 class="mt-10 text-lg font-semibold">{{ t('serviceAccount.accounts') }}</h2>
    <p v-if="error" role="alert" class="mt-4 text-sm text-red-600 dark:text-red-400">
      {{ error }}
    </p>
    <QueryState :queries="[accounts, sites, departments]">
      <div class="mt-4 grid gap-6 lg:grid-cols-[18rem_1fr]">
        <div class="space-y-4">
          <button type="button" :class="[secondaryButtonClass, 'w-full']" @click="startNew">
            {{ t('serviceAccount.new') }}
          </button>
          <nav :aria-label="t('serviceAccount.accounts')">
            <ul class="space-y-1 text-sm">
              <li v-for="account in accounts.data.value" :key="account.id">
                <button
                  type="button"
                  class="w-full rounded-md px-3 py-2 text-left transition hover:bg-slate-100 dark:hover:bg-slate-800"
                  :class="{
                    'bg-slate-100 font-semibold dark:bg-slate-800': account.id === selectedId,
                  }"
                  :aria-current="account.id === selectedId ? 'true' : undefined"
                  @click="selectedId = account.id"
                >
                  <span class="block break-words">{{ account.name }}</span>
                  <span
                    v-if="account.isDefault || placeLabel(account) !== ''"
                    class="block text-xs font-normal text-slate-500 dark:text-slate-400"
                  >
                    {{ account.isDefault ? t('serviceAccount.default') : placeLabel(account) }}
                  </span>
                </button>
              </li>
            </ul>
          </nav>
        </div>

        <div :class="[cardClass, 'space-y-6 p-5']">
          <form class="grid gap-4 sm:grid-cols-3" @submit.prevent="submit">
            <h3 class="font-semibold sm:col-span-3">
              {{ selected ? selected.name : t('serviceAccount.new') }}
            </h3>
            <div class="space-y-1.5">
              <label for="service-account-name" class="block text-sm font-medium">
                {{ t('serviceAccount.name') }}
              </label>
              <input id="service-account-name" v-model="form.name" :class="inputClass" />
            </div>
            <div class="space-y-1.5">
              <label for="service-account-site" class="block text-sm font-medium">
                {{ t('serviceAccount.sites.title') }}
              </label>
              <select id="service-account-site" v-model="form.siteId" :class="inputClass">
                <option :value="null">{{ t('serviceAccount.unspecified') }}</option>
                <option v-for="site in sites.data.value" :key="site.id" :value="site.id">
                  {{ site.name }}
                </option>
              </select>
            </div>
            <div class="space-y-1.5">
              <label for="service-account-department" class="block text-sm font-medium">
                {{ t('serviceAccount.departments.title') }}
              </label>
              <select
                id="service-account-department"
                v-model="form.departmentId"
                :class="inputClass"
              >
                <option :value="null">{{ t('serviceAccount.unspecified') }}</option>
                <option
                  v-for="department in departments.data.value"
                  :key="department.id"
                  :value="department.id"
                >
                  {{ department.name }}
                </option>
              </select>
            </div>
            <div class="flex flex-wrap gap-2 sm:col-span-3">
              <button
                type="submit"
                :class="primaryButtonClass"
                :disabled="form.name.trim() === '' || save.isPending.value"
              >
                {{ selected ? t('serviceAccount.save') : t('serviceAccount.create') }}
              </button>
              <button
                v-if="selected && !selected.isDefault"
                type="button"
                :class="[secondaryButtonClass, 'text-red-700 dark:text-red-400']"
                :disabled="deleteAccount.isPending.value"
                @click="removeSelected"
              >
                {{ t('serviceAccount.delete') }}
              </button>
            </div>
          </form>
          <ServiceAccountMembers v-if="selected" :service-account-id="selected.id" />
          <p v-else :class="[emptyStateClass, 'mt-0']">{{ t('serviceAccount.pick') }}</p>
        </div>
      </div>
    </QueryState>
  </section>
</template>
