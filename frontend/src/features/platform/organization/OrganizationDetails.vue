<script setup lang="ts">
import { ref, watch } from 'vue'
import { useI18n } from 'vue-i18n'
import { cardClass, inputClass, secondaryButtonClass } from '@/shared/ui/classes'
import {
  type CustomerCompany,
  useDeleteOrganization,
  useMoveOrganization,
  useRenameOrganization,
} from './api'
import OrganizationMembers from './OrganizationMembers.vue'
import { confirmAction } from '@/shared/ui/confirm'
import { notify } from '@/shared/ui/toast'

const props = defineProps<{
  organization: { id: string; name: string }
  company: CustomerCompany
  companies: CustomerCompany[]
}>()
const emit = defineEmits<{ deleted: []; failed: [error: Error] }>()

const { t } = useI18n()
const rename = useRenameOrganization()
const move = useMoveOrganization()
const deleteOrganization = useDeleteOrganization()
const editedName = ref('')
const companyId = ref('')

watch(
  () => [props.organization.name, props.company.id] as const,
  ([name, company]) => {
    editedName.value = name
    companyId.value = company
  },
  { immediate: true },
)

function save() {
  rename.mutate(
    { id: props.organization.id, name: editedName.value.trim() },
    {
      onError: (error) => {
        emit('failed', error)
      },
    },
  )
}

function moveToCompany() {
  move.mutate(
    { id: props.organization.id, companyId: companyId.value },
    {
      onError: (error) => {
        emit('failed', error)
      },
    },
  )
}

async function remove() {
  const { name } = props.organization
  const confirmed = await confirmAction({
    message: t('organization.deleteConfirm', { name }),
    action: t('common.delete'),
    destructive: true,
  })
  if (!confirmed) return
  deleteOrganization.mutate(props.organization.id, {
    onSuccess: () => {
      notify(t('common.deleted', { name }))
      emit('deleted')
    },
    onError: (error) => {
      emit('failed', error)
    },
  })
}
</script>

<template>
  <div :class="[cardClass, 'space-y-6 p-5']">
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
          editedName.trim() === organization.name ||
          rename.isPending.value
        "
      >
        {{ t('organization.rename') }}
      </button>
      <button
        type="button"
        :class="[secondaryButtonClass, 'text-red-700 dark:text-red-400']"
        :disabled="deleteOrganization.isPending.value"
        @click="remove"
      >
        {{ t('organization.delete') }}
      </button>
    </form>
    <form class="flex flex-wrap items-end gap-2" @submit.prevent="moveToCompany">
      <div class="min-w-64 flex-1 space-y-1.5">
        <label for="organization-company" class="block text-sm font-medium">
          {{ t('organization.company.label') }}
        </label>
        <select id="organization-company" v-model="companyId" :class="inputClass">
          <option v-for="option in companies" :key="option.id" :value="option.id">
            {{ option.name }}
          </option>
        </select>
      </div>
      <button
        type="submit"
        :class="secondaryButtonClass"
        :disabled="companyId === company.id || move.isPending.value"
      >
        {{ t('organization.company.move') }}
      </button>
    </form>
    <OrganizationMembers :organization-id="organization.id" />
  </div>
</template>
