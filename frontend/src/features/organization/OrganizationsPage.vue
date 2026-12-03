<script setup lang="ts">
import { computed, ref, watch } from 'vue'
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
  useCreateOrganization,
  useDeleteOrganization,
  useOrganizations,
  useRenameOrganization,
} from './api'
import { ServiceAccountChoice } from '@/features/service-account'
import OrganizationMembers from './OrganizationMembers.vue'

const { t } = useI18n()
const organizations = useOrganizations()
const create = useCreateOrganization()
const rename = useRenameOrganization()
const deleteOrganization = useDeleteOrganization()

const selectedId = ref<string>()
const selected = computed(() =>
  organizations.data.value?.find((organization) => organization.id === selectedId.value),
)
const newName = ref('')
const editedName = ref('')

watch(selected, (organization) => {
  editedName.value = organization?.name ?? ''
})

function messageOf(error: Error | null) {
  if (error === null) return null
  return error instanceof HttpError && error.detail !== undefined
    ? error.detail
    : t('organization.failed')
}
const error = computed(() =>
  messageOf(create.error.value ?? rename.error.value ?? deleteOrganization.error.value),
)

function add() {
  create.mutate(newName.value.trim(), {
    onSuccess: (organization) => {
      newName.value = ''
      selectedId.value = organization.id
    },
  })
}

function save() {
  if (selected.value === undefined) return
  rename.mutate({ id: selected.value.id, name: editedName.value.trim() })
}

function removeSelected() {
  const organization = selected.value
  if (
    organization === undefined ||
    !window.confirm(t('organization.deleteConfirm', { name: organization.name }))
  ) {
    return
  }
  deleteOrganization.mutate(organization.id, {
    onSuccess: () => {
      selectedId.value = undefined
    },
  })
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

    <QueryState :queries="[organizations]">
      <div class="mt-8 grid gap-6 lg:grid-cols-[18rem_1fr]">
        <div class="space-y-4">
          <ServiceAccountChoice />
          <form class="flex gap-2" @submit.prevent="add">
            <input
              v-model="newName"
              :aria-label="t('organization.name')"
              :placeholder="t('organization.name')"
              :class="inputClass"
            />
            <button
              type="submit"
              :class="[primaryButtonClass, 'shrink-0']"
              :disabled="newName.trim() === '' || create.isPending.value"
            >
              {{ t('organization.create') }}
            </button>
          </form>
          <p v-if="organizations.data.value?.length === 0" :class="emptyStateClass">
            {{ t('organization.none') }}
          </p>
          <nav v-else :aria-label="t('organization.title')">
            <ul class="space-y-1 text-sm">
              <li v-for="organization in organizations.data.value" :key="organization.id">
                <button
                  type="button"
                  class="w-full rounded-md px-3 py-2 text-left transition hover:bg-slate-100 dark:hover:bg-slate-800"
                  :class="{
                    'bg-slate-100 font-semibold dark:bg-slate-800': organization.id === selectedId,
                  }"
                  :aria-current="organization.id === selectedId ? 'true' : undefined"
                  @click="selectedId = organization.id"
                >
                  {{ organization.name }}
                </button>
              </li>
            </ul>
          </nav>
        </div>

        <div v-if="selected" :class="[cardClass, 'space-y-6 p-5']">
          <form class="flex flex-wrap items-end gap-2" @submit.prevent="save">
            <div class="min-w-64 flex-1 space-y-1.5">
              <label for="organization-name" class="block text-sm font-medium">
                {{ t('organization.name') }}
              </label>
              <input id="organization-name" v-model="editedName" :class="inputClass" />
            </div>
            <button
              type="submit"
              :class="secondaryButtonClass"
              :disabled="
                editedName.trim() === '' ||
                editedName.trim() === selected.name ||
                rename.isPending.value
              "
            >
              {{ t('organization.rename') }}
            </button>
            <button
              type="button"
              :class="[secondaryButtonClass, 'text-red-700 dark:text-red-400']"
              :disabled="deleteOrganization.isPending.value"
              @click="removeSelected"
            >
              {{ t('organization.delete') }}
            </button>
          </form>
          <OrganizationMembers :organization-id="selected.id" />
        </div>
        <p v-else :class="[emptyStateClass, 'mt-0']">{{ t('organization.pick') }}</p>
      </div>
    </QueryState>
  </section>
</template>
